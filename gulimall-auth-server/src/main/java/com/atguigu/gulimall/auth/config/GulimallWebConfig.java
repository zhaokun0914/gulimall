package com.atguigu.gulimall.auth.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 视图映射配置。
 *
 * 用视图映射替代 Controller 中只做页面跳转的空方法，例如：
 * {@code @GetMapping("/login.html") public String loginPage() { return "login"; }}
 */
@Configuration
public class GulimallWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        // 根路径与 /login.html 由 LoginController 处理，需向页面注入社交应用 Client ID
        registry.addViewController("/reg.html").setViewName("reg");
    }

}
