package com.atguigu.gulimall.cart.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.constant.CartConstant;
import com.atguigu.common.exception.RRException;
import com.atguigu.common.to.SkuInfoVo;
import com.atguigu.common.utils.R;
import com.atguigu.gulimall.cart.feign.ProductFeignService;
import com.atguigu.gulimall.cart.interceptor.CartInterceptor;
import com.atguigu.gulimall.cart.service.CartService;
import com.atguigu.gulimall.cart.to.UserInfoTo;
import com.atguigu.gulimall.cart.vo.CartItemVo;
import com.atguigu.gulimall.cart.vo.CartVo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.BoundHashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * 购物车业务实现：数据以 Hash 结构保存在 Redis，登录用户与临时用户分别使用独立 key。
 */
@Slf4j
@Service
public class CartServiceImpl implements CartService {

    /**
     * 添加购物车远程查询的超时时间（秒），避免慢调用或线程池耗尽时无限阻塞请求线程
     */
    private static final long CART_ADD_TIMEOUT_SECONDS = 2;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ProductFeignService productFeignService;

    @Autowired
    private ThreadPoolExecutor executor;

    @Override
    public CartItemVo addToCart(Long skuId, Integer num) {
        // 拿到当前用户要操作的购物车 Hash
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();

        // 购物车已有该商品时，无需远程查询，直接累加数量并写回 Redis
        String productRedisValue = (String) cartOps.get(skuId.toString());
        if (!StringUtils.isEmpty(productRedisValue)) {
            CartItemVo existItem = JSON.parseObject(productRedisValue, CartItemVo.class);
            existItem.setCount(existItem.getCount() + num);
            cartOps.put(skuId.toString(), JSON.toJSONString(existItem));
            return existItem;
        }

        // 核心数据：sku 基本信息，失败不降级
        CompletableFuture<SkuInfoVo> skuInfoFuture = CompletableFuture.supplyAsync(() -> {
            R productSkuInfo = productFeignService.getInfo(skuId);
            return productSkuInfo.getData("skuInfo", new TypeReference<SkuInfoVo>() {});
        }, executor);

        // 非核心数据：销售属性组合，失败降级为空列表，不影响加购主流程
        CompletableFuture<List<String>> skuAttrValuesFuture = CompletableFuture.supplyAsync(
                        () -> productFeignService.getSkuSaleAttrValues(skuId), executor)
                .exceptionally(ex -> {
                    logDegrade("销售属性", skuId, ex);
                    return Collections.emptyList();
                });

        // 带超时等待：非核心任务的异常已在链上降级，这里只会因核心任务失败或超时而异常完成
        try {
            CompletableFuture.allOf(skuInfoFuture, skuAttrValuesFuture)
                    .get(CART_ADD_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.error("添加购物车查询商品信息超时，skuId={}", skuId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("添加购物车查询线程被中断，skuId={}", skuId, e);
        } catch (ExecutionException e) {
            log.error("添加购物车核心数据查询失败，skuId={}", skuId, e);
        }

        // 核心数据未完成或失败则快速失败，不向 Redis 写入残缺购物项
        if (!skuInfoFuture.isDone() || skuInfoFuture.isCompletedExceptionally()) {
            throw new RRException("商品信息查询失败");
        }
        SkuInfoVo skuInfo = skuInfoFuture.join();
        if (skuInfo == null) {
            throw new RRException("商品不存在");
        }

        // 主线程统一组装，避免多个线程写同一对象
        CartItemVo cartItemVo = new CartItemVo();
        cartItemVo.setSkuId(skuInfo.getSkuId());
        cartItemVo.setTitle(skuInfo.getSkuTitle());
        cartItemVo.setImage(skuInfo.getSkuDefaultImg());
        cartItemVo.setPrice(skuInfo.getPrice());
        cartItemVo.setCount(num);
        cartItemVo.setSkuAttrValues(skuAttrValuesFuture.getNow(Collections.emptyList()));

        cartOps.put(skuId.toString(), JSON.toJSONString(cartItemVo));
        return cartItemVo;
    }

    @Override
    public CartItemVo getCartItem(Long skuId) {
        BoundHashOperations<String, Object, Object> cartOps = getCartOps();
        String productRedisValue = (String) cartOps.get(skuId.toString());
        if (StringUtils.isEmpty(productRedisValue)) {
            return null;
        }
        return JSON.parseObject(productRedisValue, CartItemVo.class);
    }

    @Override
    public CartVo getCart() {
        CartVo cartVo = new CartVo();
        UserInfoTo userInfoTo = CartInterceptor.threadLocal.get();
        if (userInfoTo.getUserId() != null) {
            // 登录：先合并临时购物车到在线购物车，再清空临时购物车
            String cartKey = CartConstant.CART_PREFIX + userInfoTo.getUserId();
            String tempCartKey = CartConstant.CART_PREFIX + userInfoTo.getUserKey();
            List<CartItemVo> tempCartItems = getCartItemList(tempCartKey);
            if (tempCartItems != null && !tempCartItems.isEmpty()) {
                for (CartItemVo item : tempCartItems) {
                    addToCart(item.getSkuId(), item.getCount());
                }
                clearCart(tempCartKey);
            }
            cartVo.setItems(getCartItemList(cartKey));
        } else {
            // 未登录：直接读取临时购物车
            String cartKey = CartConstant.CART_PREFIX + userInfoTo.getUserKey();
            cartVo.setItems(getCartItemList(cartKey));
        }
        return cartVo;
    }

    @Override
    public void clearCart(String cartKey) {
        redisTemplate.delete(cartKey);
    }

    @Override
    public void checkItem(Long skuId, Integer check) {
        CartItemVo cartItem = getCartItem(skuId);
        if (cartItem == null) {
            return;
        }
        cartItem.setCheck(check == 1);
        getCartOps().put(skuId.toString(), JSON.toJSONString(cartItem));
    }

    @Override
    public void changeItemCount(Long skuId, Integer num) {
        CartItemVo cartItem = getCartItem(skuId);
        if (cartItem == null) {
            return;
        }
        cartItem.setCount(num);
        getCartOps().put(skuId.toString(), JSON.toJSONString(cartItem));
    }

    @Override
    public void deleteItem(Long skuId) {
        getCartOps().delete(skuId.toString());
    }

    /**
     * 读取指定购物车 key 下的全部购物项，没有数据时返回 null
     */
    private List<CartItemVo> getCartItemList(String cartKey) {
        BoundHashOperations<String, Object, Object> cartOps = redisTemplate.boundHashOps(cartKey);
        List<Object> values = cartOps.values();
        if (values == null || values.isEmpty()) {
            return null;
        }
        return values.stream()
                .map(obj -> JSON.parseObject((String) obj, CartItemVo.class))
                .collect(Collectors.toList());
    }

    /**
     * 根据登录状态确定要操作的购物车：登录用户用 userId，未登录用户用 user-key
     */
    private BoundHashOperations<String, Object, Object> getCartOps() {
        UserInfoTo userInfoTo = CartInterceptor.threadLocal.get();
        String cartKey;
        if (userInfoTo.getUserId() != null) {
            cartKey = CartConstant.CART_PREFIX + userInfoTo.getUserId();
        } else {
            cartKey = CartConstant.CART_PREFIX + userInfoTo.getUserKey();
        }
        return redisTemplate.boundHashOps(cartKey);
    }

    /**
     * 记录降级日志；exceptionally 收到的常是 CompletionException，取根因便于排查。
     */
    private void logDegrade(String field, Long skuId, Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        log.warn("添加购物车{}查询失败，降级为空值，skuId={}", field, skuId, cause);
    }

}
