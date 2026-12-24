package com.atguigu.gulimall.cart.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 购物车页面跳转控制器。
 * 当前仅打通页面链路，后续接入购物车业务后由 Service 提供数据。
 */
@Controller
public class CartController {

    /**
     * 购物车列表页
     */
    @GetMapping("/cart.html")
    public String cartListPage() {
        return "index";
    }

    /**
     * 商品详情页点击「加入购物车」后的成功页
     */
    @GetMapping("/addToCart")
    public String addToCart() {
        return "success";
    }

}
