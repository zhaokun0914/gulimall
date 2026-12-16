package com.atguigu.gulimall.search.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 检索页控制器。
 *
 * 首页搜索框、商品分类统一跳转到 /list.html，
 * 由本控制器转发到 list 模板渲染检索结果页。
 */
@Controller
public class SearchController {

    /**
     * 转发到检索结果页
     */
    @GetMapping("/list.html")
    public String listPage() {
        return "list";
    }
}
