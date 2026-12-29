package com.atguigu.gulimall.order.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.exception.RRException;
import com.atguigu.common.constant.OrderConstant;
import com.atguigu.common.to.SkuHasStockVo;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import com.atguigu.common.utils.R;
import com.atguigu.common.vo.MemberRespVo;
import com.atguigu.gulimall.order.dao.OrderDao;
import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.entity.OrderItemEntity;
import com.atguigu.gulimall.order.feign.CartFeignService;
import com.atguigu.gulimall.order.feign.MemberFeignService;
import com.atguigu.gulimall.order.feign.WareFeignService;
import com.atguigu.gulimall.order.interceptor.LoginUserInterceptor;
import com.atguigu.gulimall.order.service.OrderItemService;
import com.atguigu.gulimall.order.service.OrderService;
import com.atguigu.gulimall.order.vo.MemberAddressVo;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderItemVo;
import com.atguigu.gulimall.order.vo.OrderSubmitVo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
 import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;


@Slf4j
@Service("orderService")
public class OrderServiceImpl extends ServiceImpl<OrderDao, OrderEntity> implements OrderService {

    /**
     * 订单确认页远程查询的超时时间（秒），避免慢调用无限阻塞请求线程
     */
    private static final long CONFIRM_ORDER_TIMEOUT_SECONDS = 2;

    /**
     * 原子校验并删除订单防重令牌的 Lua 脚本：
     * 令牌一致时删除并返回 1，否则返回 0，避免 get 与 delete 分开执行时的并发重复提交问题。
     */
    private static final String ORDER_TOKEN_CHECK_LUA =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
            "    return redis.call('del', KEYS[1]) " +
            "else " +
            "    return 0 " +
            "end";

    @Autowired
    private MemberFeignService memberFeignService;

    @Autowired
    private CartFeignService cartFeignService;

    @Autowired
    private WareFeignService wareFeignService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private OrderItemService orderItemService;

    @Autowired
    private ThreadPoolExecutor executor;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<OrderEntity> page = this.page(
                new Query<OrderEntity>().getPage(params),
                new QueryWrapper<OrderEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public OrderConfirmVo confirmOrder() {
        OrderConfirmVo confirmVo = new OrderConfirmVo();
        MemberRespVo memberRespVo = LoginUserInterceptor.loginUser.get();
        if (memberRespVo == null) {
            throw new RRException("用户未登录");
        }

        // 在主线程捕获当前请求上下文，交给异步任务在工作线程中恢复，
        // 否则 RequestContextHolder 在线程池线程中取不到请求，Feign 拦截器会丢失 Cookie
        RequestAttributes requestAttributes = RequestContextHolder.getRequestAttributes();

        // 1. 异步远程查询会员的收货地址列表
        CompletableFuture<List<MemberAddressVo>> addressFuture = CompletableFuture.supplyAsync(
                withRequestContext(() -> {
                    R addressResp = memberFeignService.getAddress(memberRespVo.getId());
                    if (addressResp.getCode() != 0) {
                        log.error("查询会员收货地址失败，memberId={}，msg={}",
                                memberRespVo.getId(), addressResp.get("msg"));
                        throw new RRException("查询收货地址失败");
                    }
                    return addressResp.getData("addresses", new TypeReference<List<MemberAddressVo>>() {});
                }, requestAttributes), executor);

        // 2. 异步远程查询当前用户购物车中已勾选的购物项
        CompletableFuture<List<OrderItemVo>> itemsFuture = CompletableFuture.supplyAsync(
                withRequestContext(() -> cartFeignService.getCurrentUserCartItems(), requestAttributes),
                executor);

        // 3. 拿到购物项后异步查询这些 sku 的库存状态
        CompletableFuture<Map<Long, Boolean>> stocksFuture = itemsFuture.thenApplyAsync(
                withRequestContextFunc(items -> {
                    List<Long> skuIds = items.stream()
                            .map(OrderItemVo::getSkuId)
                            .collect(Collectors.toList());
                    if (skuIds.isEmpty()) {
                        return Collections.<Long, Boolean>emptyMap();
                    }
                    R stockResp = wareFeignService.getSkuHasStock(skuIds);
                    if (stockResp.getCode() != 0) {
                        log.error("查询商品库存失败，skuIds={}，msg={}", skuIds, stockResp.get("msg"));
                        throw new RRException("查询库存失败");
                    }
                    List<SkuHasStockVo> stockVos = stockResp.getData(
                            new TypeReference<List<SkuHasStockVo>>() {});
                    if (stockVos == null) {
                        return Collections.<Long, Boolean>emptyMap();
                    }
                    return stockVos.stream().collect(Collectors.toMap(
                            SkuHasStockVo::getSkuId, SkuHasStockVo::getHasStock, (a, b) -> a));
                }, requestAttributes), executor);

        // 带超时等待：收货地址与购物项并行，库存查询在购物项完成后串行执行
        try {
            CompletableFuture.allOf(addressFuture, itemsFuture, stocksFuture)
                    .get(CONFIRM_ORDER_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.error("订单确认页数据查询超时，memberId={}", memberRespVo.getId(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("订单确认页数据查询线程被中断，memberId={}", memberRespVo.getId(), e);
        } catch (ExecutionException e) {
            log.error("订单确认页数据查询失败，memberId={}", memberRespVo.getId(), e);
        }

        // 任一核心数据未完成或失败则快速失败，不展示残缺的订单确认页
        if (!addressFuture.isDone() || addressFuture.isCompletedExceptionally()
                || !itemsFuture.isDone() || itemsFuture.isCompletedExceptionally()
                || !stocksFuture.isDone() || stocksFuture.isCompletedExceptionally()) {
            throw new RRException("订单确认页数据获取失败");
        }

        confirmVo.setMemberAddressVos(addressFuture.getNow(Collections.emptyList()));
        confirmVo.setItems(itemsFuture.getNow(Collections.emptyList()));
        confirmVo.setStocks(stocksFuture.getNow(Collections.emptyMap()));
        // 4. 会员积分（来自登录信息，无需远程查询）
        confirmVo.setIntegration(memberRespVo.getIntegration());

        // 5. 生成防重提交令牌并缓存到 Redis，提交订单时校验并删除
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(OrderConstant.USER_ORDER_TOKEN_PREFIX + memberRespVo.getId(),
                token, 30, TimeUnit.MINUTES);
        confirmVo.setOrderToken(token);

        return confirmVo;
    }

    @Override
    public OrderEntity submitOrder(OrderSubmitVo vo) {
        MemberRespVo memberRespVo = LoginUserInterceptor.loginUser.get();
        if (memberRespVo == null) {
            throw new RRException("用户未登录");
        }

        // 1. 通过 Lua 脚本原子校验并删除防重提交令牌，避免并发重复提交
        String tokenKey = OrderConstant.USER_ORDER_TOKEN_PREFIX + memberRespVo.getId();
        if (vo.getOrderToken() == null) {
            throw new RRException("订单令牌校验失败，请刷新页面后重新提交");
        }
        Long tokenResult = redisTemplate.execute(
                new DefaultRedisScript<>(ORDER_TOKEN_CHECK_LUA, Long.class),
                Collections.singletonList(tokenKey),
                vo.getOrderToken());
        if (tokenResult == null || tokenResult == 0) {
            throw new RRException("订单令牌校验失败，请刷新页面后重新提交");
        }

        // 2. 获取当前购物项与收货地址
        List<OrderItemVo> items = cartFeignService.getCurrentUserCartItems();
        if (items == null || items.isEmpty()) {
            throw new RRException("购物车中没有可结算的商品");
        }
        R addressResp = memberFeignService.getAddress(memberRespVo.getId());
        List<MemberAddressVo> addresses = addressResp.getData("addresses",
                new TypeReference<List<MemberAddressVo>>() {});
        MemberAddressVo address = addresses == null ? null : addresses.stream()
                .filter(addr -> addr.getId() != null && addr.getId().equals(vo.getAddrId()))
                .findFirst().orElse(null);
        if (address == null) {
            throw new RRException("收货地址不存在");
        }

        // 3. 计算金额
        BigDecimal totalAmount = items.stream()
                .map(item -> item.getPrice().multiply(new BigDecimal(item.getCount())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal payAmount = vo.getPayPrice() != null ? vo.getPayPrice() : totalAmount;
        BigDecimal freightAmount = payAmount.subtract(totalAmount).max(BigDecimal.ZERO);

        // 4. 保存订单与订单项
        String orderSn = System.currentTimeMillis()
                + String.valueOf(ThreadLocalRandom.current().nextInt(1000, 10000));
        OrderEntity order = new OrderEntity();
        order.setMemberId(memberRespVo.getId());
        order.setMemberUsername(memberRespVo.getUsername());
        order.setOrderSn(orderSn);
        order.setCreateTime(new Date());
        order.setTotalAmount(totalAmount);
        order.setPayAmount(payAmount);
        order.setFreightAmount(freightAmount);
        order.setPromotionAmount(BigDecimal.ZERO);
        order.setIntegrationAmount(BigDecimal.ZERO);
        order.setCouponAmount(BigDecimal.ZERO);
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setPayType(vo.getPayType() == null ? 1 : vo.getPayType());
        order.setSourceType(0);
        order.setStatus(0);
        order.setAutoConfirmDay(7);
        order.setIntegration(0);
        order.setGrowth(0);
        order.setReceiverName(address.getName());
        order.setReceiverPhone(address.getPhone());
        order.setReceiverPostCode(address.getPostCode());
        order.setReceiverProvince(address.getProvince());
        order.setReceiverCity(address.getCity());
        order.setReceiverRegion(address.getRegion());
        order.setReceiverDetailAddress(address.getDetailAddress());
        order.setNote(vo.getNote());
        order.setConfirmStatus(0);
        order.setDeleteStatus(0);
        order.setUseIntegration(0);
        this.save(order);

        List<OrderItemEntity> orderItems = items.stream().map(item -> {
            OrderItemEntity orderItem = new OrderItemEntity();
            orderItem.setOrderId(order.getId());
            orderItem.setOrderSn(orderSn);
            orderItem.setSkuId(item.getSkuId());
            orderItem.setSkuName(item.getTitle());
            orderItem.setSkuPic(item.getImage());
            orderItem.setSkuPrice(item.getPrice());
            orderItem.setSkuQuantity(item.getCount());
            orderItem.setSkuAttrsVals(JSON.toJSONString(item.getSkuAttrValues()));
            orderItem.setPromotionAmount(BigDecimal.ZERO);
            orderItem.setCouponAmount(BigDecimal.ZERO);
            orderItem.setIntegrationAmount(BigDecimal.ZERO);
            orderItem.setRealAmount(item.getPrice().multiply(new BigDecimal(item.getCount())));
            orderItem.setGiftIntegration(0);
            orderItem.setGiftGrowth(0);
            return orderItem;
        }).collect(Collectors.toList());
        orderItemService.saveBatch(orderItems);

        return order;
    }

    /**
     * 包装异步任务：在工作线程中恢复提交任务时捕获的请求上下文，执行结束后清理，
     * 既保证异步 Feign 调用能读取到 Cookie 等请求头，也避免线程复用时上下文串用。
     */
    private <T> Supplier<T> withRequestContext(Supplier<T> supplier, RequestAttributes requestAttributes) {
        return () -> {
            try {
                if (requestAttributes != null) {
                    RequestContextHolder.setRequestAttributes(requestAttributes, true);
                }
                return supplier.get();
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
        };
    }

    /**
     * 函数式异步任务的请求上下文包装，用于依赖前序任务的 CompletableFuture 链式调用。
     */
    private <T, R> Function<T, R> withRequestContextFunc(Function<T, R> function,
                                                         RequestAttributes requestAttributes) {
        return input -> {
            try {
                if (requestAttributes != null) {
                    RequestContextHolder.setRequestAttributes(requestAttributes, true);
                }
                return function.apply(input);
            } finally {
                RequestContextHolder.resetRequestAttributes();
            }
        };
    }

}
