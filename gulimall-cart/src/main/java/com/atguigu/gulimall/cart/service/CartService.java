package com.atguigu.gulimall.cart.service;

import com.atguigu.gulimall.cart.vo.CartItemVo;
import com.atguigu.gulimall.cart.vo.CartVo;

import java.util.List;

/**
 * 购物车业务
 */
public interface CartService {

    /**
     * 将指定商品添加到当前用户的购物车，返回添加后的购物项
     */
    CartItemVo addToCart(Long skuId, Integer num);

    /**
     * 获取购物车中指定的购物项，不存在时返回 null
     */
    CartItemVo getCartItem(Long skuId);

    /**
     * 获取当前用户的购物车；已登录时将临时购物车合并到在线购物车并清空临时购物车
     */
    CartVo getCart();

    /**
     * 清空指定 key 的购物车
     */
    void clearCart(String cartKey);

    /**
     * 修改购物项的选中状态
     */
    void checkItem(Long skuId, Integer check);

    /**
     * 修改购物项数量
     */
    void changeItemCount(Long skuId, Integer num);

    /**
     * 删除购物项
     */
    void deleteItem(Long skuId);

    /**
     * 获取当前登录用户购物车中已勾选的购物项，并刷新为商品最新价格
     */
    List<CartItemVo> getUserCartItems();

}
