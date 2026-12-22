package com.atguigu.gulimall.auth.controller;

import org.springframework.stereotype.Controller;

/**
 * 认证服务控制器。
 *
 * 页面跳转由 {@link com.atguigu.gulimall.auth.config.GulimallWebConfig} 的视图映射完成，
 * 省去下面这类只做跳转的空方法。后续登录、注册等带业务逻辑的接口放到这里。
 */
@Controller
public class LoginController {

    /*
    @GetMapping("/login.html")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/reg.html")
    public String regPage() {
        return "reg";
    }
    */

}
