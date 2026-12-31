package com.atguigu.gulimall.order.service.impl;

import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.exception.NoStockException;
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
import com.atguigu.gulimall.order.enums.OrderStatusEnum;
import com.atguigu.gulimall.order.feign.CartFeignService;
import com.atguigu.gulimall.order.feign.MemberFeignService;
import com.atguigu.gulimall.order.feign.ProductFeignService;
import com.atguigu.gulimall.order.feign.WareFeignService;
import com.atguigu.gulimall.order.interceptor.LoginUserInterceptor;
import com.atguigu.gulimall.order.service.OrderItemService;
import com.atguigu.gulimall.order.service.OrderService;
import com.atguigu.gulimall.order.to.OrderCreateTo;
import com.atguigu.gulimall.order.to.SpuInfoTo;
import com.atguigu.gulimall.order.vo.FareVo;
import com.atguigu.gulimall.order.vo.MemberAddressVo;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderItemVo;
import com.atguigu.gulimall.order.vo.OrderSubmitVo;
import com.atguigu.gulimall.order.vo.SubmitOrderResponseVo;
import com.atguigu.gulimall.order.vo.WareSkuLockVo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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
     * 订单号时间部分格式：年月日时分秒
     */
    private static final DateTimeFormatter ORDER_SN_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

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
    private ProductFeignService productFeignService;

    @Autowired
    private ThreadPoolExecutor executor;

    /**
     * 本地事务传播行为示例（在同一个 service 内用代理对象调用本类事务方法）：
     * 若直接调用 this.b()/b()，属于同类内部调用，绕过了事务代理对象，
     * b、c 上的 @Transactional 设置都会失效，与 a 共用同一个事务；
     * 通过 AopContext.currentProxy() 拿到代理对象再调用，b、c 的事务设置才会生效。
     */
    @Transactional(timeout = 30)
    @Override
    public void a() {
        // b(); // 直接调用：a 事务传播给 b 事务，b 的事务设置失效
        // c(); // 直接调用：不会新建事务，仍与 a 共用同一个事务
        // 解决方案：使用代理对象调用，事务传播行为生效
        OrderService orderService = (OrderService) AopContext.currentProxy();
        orderService.b();
        orderService.c();
    }

    /**
     * REQUIRED：当前存在事务则加入，timeout 等设置以 a 的事务为准（此处 2 秒不生效）
     */
    @Transactional(propagation = Propagation.REQUIRED, timeout = 2)
    @Override
    public void b() {
    }

    /**
     * REQUIRES_NEW：挂起 a 的事务，单独开启一个新事务，a 回滚不影响 c
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public void c() {
    }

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

    /**
     * 提交订单：标注 @GlobalTransactional 作为 Seata 全局事务入口（TM），
     * 下单过程中远程调用的库存锁定等分支事务（RM）会统一注册到 TC，
     * 任意分支失败或订单本地事务回滚时，由 TC 协调所有分支一起回滚。
     */
    @GlobalTransactional(name = "gulimall-order-submit", rollbackFor = Exception.class)
    @Transactional
    @Override
    public SubmitOrderResponseVo submitOrder(OrderSubmitVo submitVo) {
        SubmitOrderResponseVo responseVo = new SubmitOrderResponseVo();
        responseVo.setCode(0);
        // 1. 验证防重令牌
        MemberRespVo memberRespVo = LoginUserInterceptor.loginUser.get();
        String script = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";
        Long execute = redisTemplate.execute(
                new DefaultRedisScript<>(script, Long.class),
                Collections.singletonList(OrderConstant.USER_ORDER_TOKEN_PREFIX + memberRespVo.getId()),
                submitVo.getOrderToken());
        if (execute == null || execute == 0L) {
            // 1.1 防重令牌验证失败
            responseVo.setCode(1);
            return responseVo;
        } else {
            // 2. 创建订单、订单项
            OrderCreateTo order = createOrder(memberRespVo, submitVo);
            // 2.1 订单验价：对比后端计算的应付金额与前端提交的支付金额
            BigDecimal payAmount = order.getOrder().getPayAmount();
            BigDecimal payPrice = submitVo.getPayPrice();
            if (Math.abs(payAmount.subtract(payPrice).doubleValue()) < 0.01) {
                // 3. 保存订单
                saveOrder(order);
                // 4. 锁定库存
                WareSkuLockVo lockVo = new WareSkuLockVo();
                lockVo.setOrderSn(order.getOrder().getOrderSn());
                List<OrderItemVo> locks = order.getOrderItems().stream().map(item -> {
                    OrderItemVo itemVo = new OrderItemVo();
                    itemVo.setSkuId(item.getSkuId());
                    itemVo.setTitle(item.getSkuName());
                    itemVo.setCount(item.getSkuQuantity());
                    return itemVo;
                }).collect(Collectors.toList());
                lockVo.setLocks(locks);

                R lockResp = wareFeignService.orderLockStock(lockVo);
                if (lockResp.getCode() == 0) {
                    // 锁定库存成功
                    responseVo.setOrder(order.getOrder());
                    responseVo.setCode(0);
                    return responseVo;
                } else {
                    // 锁定库存失败：抛出运行时异常触发本地事务回滚，撤销已保存的订单与订单项
                    log.error("锁定库存失败，orderSn={}，msg={}",
                            order.getOrder().getOrderSn(), lockResp.get("msg"));
                    throw new NoStockException("商品库存不足，锁定库存失败");
                }
            } else {
                // 价格发生了变化
                responseVo.setCode(2);
                return responseVo;
            }
        }
    }

    private void saveOrder(OrderCreateTo orderCreateTo) {
        OrderEntity order = orderCreateTo.getOrder();
        order.setCreateTime(new Date());
        order.setModifyTime(new Date());
        this.save(order);
        List<OrderItemEntity> orderItems = orderCreateTo.getOrderItems();
        if (orderItems != null && !orderItems.isEmpty()) {
            orderItems.forEach(item -> {
                item.setOrderId(order.getId());
                item.setOrderSn(order.getOrderSn());
            });
            orderItemService.saveBatch(orderItems);
        }
    }

    private OrderCreateTo createOrder(MemberRespVo memberRespVo, OrderSubmitVo submitVo) {
        OrderCreateTo createTo = new OrderCreateTo();

        // 订单号：14 位时间（精确到秒）+ 5 位随机数，共 19 位，避免超出 order_sn 字段长度限制
        String orderSn = LocalDateTime.now().format(ORDER_SN_TIME_FORMATTER)
                + String.format("%05d", ThreadLocalRandom.current().nextInt(100000));

        // 构建订单
        OrderEntity entity = buildOrder(memberRespVo, submitVo, orderSn);

        // 构建订单项
        List<OrderItemEntity> orderItemEntities = buildOrderItems(orderSn);

        // 计算价格
        computePrice(entity, orderItemEntities);

        createTo.setOrder(entity);
        createTo.setOrderItems(orderItemEntities);
        return createTo;
    }

    /**
     * 计算订单价格：汇总各订单项金额与优惠，得出订单总额、应付总额、积分与成长值
     */
    private void computePrice(OrderEntity orderEntity, List<OrderItemEntity> orderItemEntities) {
        BigDecimal total = new BigDecimal("0.0");
        BigDecimal coupon = new BigDecimal("0.0");
        BigDecimal integration = new BigDecimal("0.0");
        BigDecimal promotion = new BigDecimal("0.0");
        BigDecimal gift = new BigDecimal("0.0");
        BigDecimal growth = new BigDecimal("0.0");
        for (OrderItemEntity entity : orderItemEntities) {
            total = total.add(entity.getRealAmount());
            coupon = coupon.add(entity.getCouponAmount());
            integration = integration.add(entity.getIntegrationAmount());
            promotion = promotion.add(entity.getPromotionAmount());
            gift = gift.add(new BigDecimal(entity.getGiftIntegration().toString()));
            growth = growth.add(new BigDecimal(entity.getGiftGrowth().toString()));
        }

        // 订单总价
        orderEntity.setTotalAmount(total);
        orderEntity.setCouponAmount(coupon);
        orderEntity.setIntegrationAmount(integration);
        orderEntity.setPromotionAmount(promotion);
        // 应付总额 = 订单总价 + 运费
        orderEntity.setPayAmount(total.add(orderEntity.getFreightAmount()));

        // 设置积分、成长值
        orderEntity.setIntegration(gift.intValue());
        orderEntity.setGrowth(growth.intValue());

        // 设置删除状态
        orderEntity.setDeleteStatus(0);
    }

    private List<OrderItemEntity> buildOrderItems(String orderSn) {
        List<OrderItemVo> currentUserCartItems = cartFeignService.getCurrentUserCartItems();
        if (currentUserCartItems != null && !currentUserCartItems.isEmpty()) {
            return currentUserCartItems.stream()
                    .map(item -> {
                        OrderItemEntity itemEntity = buildOrderItem(item);
                        itemEntity.setOrderSn(orderSn);
                        return itemEntity;
                    })
                    .collect(Collectors.toList());
        }
        return new ArrayList<>();
    }

    /**
     * 构造单个订单项：商品 SPU/SKU 信息、购买数量、赠送积分成长值、优惠与实付金额
     */
    private OrderItemEntity buildOrderItem(OrderItemVo item) {
        OrderItemEntity itemEntity = new OrderItemEntity();

        // 1、订单信息（订单号、订单 id 在保存订单时回填）

        // 2、商品的 SPU 信息
        Long skuId = item.getSkuId();
        R spuResp = productFeignService.getSpuBySkuId(skuId);
        if (spuResp.getCode() != 0) {
            log.error("查询商品 SPU 信息失败，skuId={}，msg={}", skuId, spuResp.get("msg"));
            throw new RRException("查询商品信息失败");
        }
        SpuInfoTo spuInfo = spuResp.getData(new TypeReference<SpuInfoTo>() {});
        if (spuInfo == null) {
            throw new RRException("商品信息不存在");
        }
        itemEntity.setSpuId(spuInfo.getId());
        itemEntity.setSpuBrand(spuInfo.getBrandId() == null ? null : spuInfo.getBrandId().toString());
        itemEntity.setSpuName(spuInfo.getSpuName());
        itemEntity.setCategoryId(spuInfo.getCatalogId());

        // 3、商品的 SKU 信息
        itemEntity.setSkuId(skuId);
        itemEntity.setSkuName(item.getTitle());
        itemEntity.setSkuPic(item.getImage());
        itemEntity.setSkuPrice(item.getPrice());
        String skuAttrsVals = StringUtils.collectionToDelimitedString(item.getSkuAttrValues(), ";");
        itemEntity.setSkuAttrsVals(skuAttrsVals);
        itemEntity.setSkuQuantity(item.getCount());

        // 4、优惠信息（暂不做优惠计算）

        // 5、积分信息：按商品总价赠送成长值与积分
        BigDecimal totalPrice = item.getPrice().multiply(new BigDecimal(item.getCount()));
        itemEntity.setGiftGrowth(totalPrice.intValue());
        itemEntity.setGiftIntegration(totalPrice.intValue());

        // 6、订单项的价格信息
        itemEntity.setPromotionAmount(new BigDecimal("0"));
        itemEntity.setCouponAmount(new BigDecimal("0"));
        itemEntity.setIntegrationAmount(new BigDecimal("0"));
        // 当前订单项的实际金额 = 总额 - 各种优惠
        BigDecimal realAmount = totalPrice.subtract(itemEntity.getPromotionAmount())
                .subtract(itemEntity.getCouponAmount())
                .subtract(itemEntity.getIntegrationAmount());
        itemEntity.setRealAmount(realAmount);

        return itemEntity;
    }

    private OrderEntity buildOrder(MemberRespVo memberRespVo, OrderSubmitVo submitVo, String orderSn) {

        OrderEntity orderEntity = new OrderEntity();

        orderEntity.setOrderSn(orderSn);

        // 2) 设置用户信息
        orderEntity.setMemberId(memberRespVo.getId());
        orderEntity.setMemberUsername(memberRespVo.getUsername());

        // 3) 获取邮费和收件人信息并设置
        R fareResp = wareFeignService.getFare(submitVo.getAddrId());
        if (fareResp.getCode() != 0) {
            log.error("查询运费失败，addrId={}，msg={}", submitVo.getAddrId(), fareResp.get("msg"));
            throw new RRException("查询运费失败");
        }
        FareVo fareVo = fareResp.getData(new TypeReference<FareVo>() {});
        if (fareVo == null) {
            throw new RRException("收货地址不存在");
        }
        BigDecimal fare = fareVo.getFare();
        orderEntity.setFreightAmount(fare);
        MemberAddressVo address = fareVo.getAddress();
        orderEntity.setReceiverName(address.getName());
        orderEntity.setReceiverPhone(address.getPhone());
        orderEntity.setReceiverPostCode(address.getPostCode());
        orderEntity.setReceiverProvince(address.getProvince());
        orderEntity.setReceiverCity(address.getCity());
        orderEntity.setReceiverRegion(address.getRegion());
        orderEntity.setReceiverDetailAddress(address.getDetailAddress());

        // 4) 设置订单相关的状态信息
        orderEntity.setStatus(OrderStatusEnum.CREATE_NEW.getCode());
        orderEntity.setConfirmStatus(0);
        orderEntity.setAutoConfirmDay(7);

        return orderEntity;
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
