package com.atguigu.gulimall.product.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 商品详情页页面跳转
 */
@Controller
public class ItemController {

    /**
     * 展示当前 sku 的详情页面：item.gulimall.com/{skuId}.html
     */
    @GetMapping("/{skuId}.html")
    public String skuItem(@PathVariable("skuId") Long skuId) {
        System.out.println("准备查询" + skuId + "的详情");
        return "item";
    }
}
