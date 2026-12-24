package com.atguigu.gulimall.ssoserver.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletResponse;
import java.util.UUID;

@Controller
public class LoginController {

    @Autowired
    private StringRedisTemplate redisTemplate;

    /**
     * 根据 token 从 Redis 查询对应的登录用户信息
     */
    @ResponseBody
    @GetMapping("/userInfo")
    public String userInfo(@RequestParam("token") String token) {
        return redisTemplate.opsForValue().get(token);
    }

    /**
     * 前往中央认证服务器登录页：
     * 若浏览器已携带 sso_token（曾登录过），直接带 token 跳回，无需再次登录
     */
    @GetMapping("/login.html")
    public String loginPage(@RequestParam("redirect_url") String url, Model model,
                            @CookieValue(value = "sso_token", required = false) String ssoToken) {
        if (!StringUtils.isEmpty(ssoToken)) {
            return "redirect:" + url + "?token=" + ssoToken;
        }
        // 将回跳地址放入请求域，由登录页隐藏域带到 /doLogin
        model.addAttribute("url", url);
        return "login";
    }

    /**
     * 处理登录请求：登录成功保存用户状态到 Redis，给认证服务器域名留 Cookie，并带 token 重定向回原地址
     */
    @PostMapping("/doLogin")
    public String doLogin(@RequestParam("username") String username,
                          @RequestParam("password") String password,
                          @RequestParam("url") String url,
                          HttpServletResponse response) {
        if (!StringUtils.isEmpty(username) && !StringUtils.isEmpty(password)) {
            String uuid = UUID.randomUUID().toString().replace("-", "");
            // 保存登录用户的令牌，供各客户端按 token 换取用户信息
            redisTemplate.opsForValue().set(uuid, username);
            // 给 ssoserver.com 域名留痕，以后访问登录页可免登录
            Cookie ssoToken = new Cookie("sso_token", uuid);
            response.addCookie(ssoToken);
            return "redirect:" + url + "?token=" + uuid;
        }
        return "login";
    }

}
