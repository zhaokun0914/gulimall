package com.atguigu.gulimall.product;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 商品服务启动类。
 *
 * 启动 gulimall-product 微服务，扫描 MyBatis-Plus 的 DAO 接口，
 * 并将服务注册到 Nacos，供网关和其他微服务发现与调用。
 */
@EnableCaching // 开启 Spring Cache 缓存功能
@EnableFeignClients(basePackages = "com.atguigu.gulimall.product.feign") // 扫描 Feign 客户端接口，开启远程调用
@EnableDiscoveryClient // 开启服务注册与发现，将当前服务注册到 Nacos
@MapperScan("com.atguigu.gulimall.product.dao") // 扫描 DAO 接口，交由 MyBatis 生成代理实现
@SpringBootApplication // 标记为 Spring Boot 应用，开启自动配置与组件扫描
public class GulimallProductApplication {

    public static void main(String[] args) {
        // 清除系统 SOCKS 代理，避免本机代理配置影响 Nacos、MySQL 等连接
        System.setProperty("socksProxyHost", "");
        SpringApplication.run(GulimallProductApplication.class, args);
    }

}
