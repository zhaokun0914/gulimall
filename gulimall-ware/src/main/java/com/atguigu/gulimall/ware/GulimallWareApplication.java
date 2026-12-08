package com.atguigu.gulimall.ware;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * 仓储服务启动类。
 *
 * 启动 gulimall-ware 微服务，使用 Nacos 作为注册与配置中心。
 */
@EnableTransactionManagement
@MapperScan("com.atguigu.gulimall.ware.dao")
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.atguigu.gulimall.ware.feign")
@SpringBootApplication // 标记为 Spring Boot 应用，开启自动配置与组件扫描
public class GulimallWareApplication {

	public static void main(String[] args) {
		// 清除系统 SOCKS 代理，避免本机代理配置影响 Nacos、MySQL 等连接
		System.setProperty("socksProxyHost", "");
		SpringApplication.run(GulimallWareApplication.class, args);
	}

}
