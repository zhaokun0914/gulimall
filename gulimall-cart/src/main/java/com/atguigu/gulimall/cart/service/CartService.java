package com.atguigu.gulimall.cart.service;

import com.atguigu.gulimall.cart.vo.CartItemVo;

/**
 * 购物车业务
 */
public interface CartService {

    /**
     * 将指定商品添加到当前用户的购物车，返回添加后的购物项
     */
    CartItemVo addToCart(Long skuId, Integer num);

}
