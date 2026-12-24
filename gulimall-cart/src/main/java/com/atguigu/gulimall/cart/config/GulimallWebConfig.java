package com.atguigu.gulimall.cart.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 购物车页面视图映射：根路径由 index.html 兜底，/cart.html 与 /success.html 直接返回对应页面。
 */
@Configuration
public class GulimallWebConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/cart.html").setViewName("index");
        registry.addViewController("/success.html").setViewName("success");
    }

}
