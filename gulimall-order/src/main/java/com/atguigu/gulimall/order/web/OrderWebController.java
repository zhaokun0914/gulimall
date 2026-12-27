package com.atguigu.gulimall.order.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 订单服务门户页面控制器
 */
@Controller
public class OrderWebController {

    /**
     * 跳转到订单确认（结算）页
     */
    @GetMapping("/toTrade")
    public String toTrade() {
        return "confirm";
    }

    /**
     * 通用页面映射：/list.html、/detail.html、/pay.html 等直接返回对应模板
     */
    @GetMapping("/{page}.html")
    public String page(@PathVariable("page") String page) {
        return page;
    }
}
