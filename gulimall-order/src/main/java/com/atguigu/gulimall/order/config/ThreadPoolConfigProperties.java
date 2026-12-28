package com.atguigu.gulimall.order.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 订单服务线程池配置属性：对应配置中心或 application.yaml 中的 gulimall.thread.*
 */
@ConfigurationProperties(prefix = "gulimall.thread")
@Component
@Data
public class ThreadPoolConfigProperties {

    /**
     * 核心线程数
     */
    private Integer coreSize = 20;

    /**
     * 最大线程数
     */
    private Integer maxSize = 200;

    /**
     * 空闲线程存活时间（秒）
     */
    private Integer keepAliveTime = 10;
}
