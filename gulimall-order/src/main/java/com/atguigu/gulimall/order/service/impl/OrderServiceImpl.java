package com.atguigu.gulimall.order.service.impl;

import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.exception.RRException;
import com.atguigu.common.to.SkuHasStockVo;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import com.atguigu.common.utils.R;
import com.atguigu.common.vo.MemberRespVo;
import com.atguigu.gulimall.order.dao.OrderDao;
import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.feign.CartFeignService;
import com.atguigu.gulimall.order.feign.MemberFeignService;
import com.atguigu.gulimall.order.feign.WareFeignService;
import com.atguigu.gulimall.order.interceptor.LoginUserInterceptor;
import com.atguigu.gulimall.order.service.OrderService;
import com.atguigu.gulimall.order.vo.MemberAddressVo;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderItemVo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
 import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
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

    @Autowired
    private MemberFeignService memberFeignService;

    @Autowired
    private CartFeignService cartFeignService;

    @Autowired
    private WareFeignService wareFeignService;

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

        return confirmVo;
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
