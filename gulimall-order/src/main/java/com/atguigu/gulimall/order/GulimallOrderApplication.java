package com.atguigu.gulimall.order;

import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 订单服务启动类。
 *
 * 启动 gulimall-order 微服务，使用 Nacos 作为注册与配置中心。
 */
@EnableDiscoveryClient // 开启服务注册发现，供网关按服务名路由
@EnableFeignClients(basePackages = "com.atguigu.gulimall.order.feign") // 扫描 Feign 客户端接口，远程调用会员、购物车等服务
@EnableRabbit // 开启 RabbitMQ 注解支持，使 @RabbitListener 生效
@EnableTransactionManagement(proxyTargetClass = true) // 开启事务管理，并使用 CGLIB 代理（无接口也可代理）
@EnableAspectJAutoProxy(exposeProxy = true) // 开启 AspectJ 动态代理并暴露代理对象，供 AopContext.currentProxy() 获取
@SpringBootApplication // 标记为 Spring Boot 应用，开启自动配置与组件扫描
public class GulimallOrderApplication {

    public static void main(String[] args) {
        // 清除系统 SOCKS 代理，避免本机代理配置影响 Nacos、MySQL 等连接
        System.setProperty("socksProxyHost", "");
        SpringApplication.run(GulimallOrderApplication.class, args);
    }

}
