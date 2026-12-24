package com.atguigu.gulimall.ssoserver.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    /**
     * 前往中央认证服务器登录页，redirect_url 标识登录成功后要回跳的地址
     */
    @GetMapping("/login.html")
    public String loginPage(@RequestParam("redirect_url") String url) {
        return "login";
    }

    /**
     * 处理登录请求，登录成功后需跳回 redirect_url
     */
    @PostMapping("/doLogin")
    public String doLogin() {
        return "login";
    }

}
