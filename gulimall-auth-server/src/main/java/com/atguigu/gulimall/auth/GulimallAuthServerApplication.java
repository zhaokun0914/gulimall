package com.atguigu.gulimall.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 认证中心启动类。
 *
 * 负责登录、注册等认证能力，后续还会集成社交登录、OAuth2.0、单点登录。
 */
@EnableFeignClients // 开启远程调用，认证服务通过 Feign 调用会员服务等
@EnableDiscoveryClient // 开启服务注册与发现，注册到 Nacos
@SpringBootApplication
public class GulimallAuthServerApplication {

    public static void main(String[] args) {
        // 清除系统 SOCKS 代理，避免本机代理配置影响 Nacos 等连接
        System.setProperty("socksProxyHost", "");
        SpringApplication.run(GulimallAuthServerApplication.class, args);
    }

}
