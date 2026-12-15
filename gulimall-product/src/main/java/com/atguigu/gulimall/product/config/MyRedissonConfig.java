package com.atguigu.gulimall.product.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

/**
 * Redisson 整合配置。
 * 所有对 Redisson 的使用都通过 RedissonClient 完成。
 */
@Configuration
public class MyRedissonConfig {

    /**
     * 单节点 Redis 模式：根据 Config 创建 RedissonClient 实例。
     * Redis url 必须以 redis:// 或 rediss:// 开头。
     */
    @Bean(destroyMethod = "shutdown")
    public RedissonClient redisson() throws IOException {
        Config config = new Config();
        config.useSingleServer().setAddress("redis://127.0.0.1:6379");
        return Redisson.create(config);
    }
}
