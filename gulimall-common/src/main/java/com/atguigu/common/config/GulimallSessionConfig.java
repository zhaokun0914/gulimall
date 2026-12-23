package com.atguigu.common.config;

import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * 通用 Spring Session 配置。
 *
 * 放在 common 中由 spring.factories 自动装载，所有依赖 gulimall-common 的 Servlet 微服务
 * 只需在配置中心开启 {@code spring.session.store-type=redis}，即可将 Session 统一存入 Redis，
 * 并在 gulimall.com 的各子域之间共享登录状态，无需在每个服务中重复引入依赖与编写配置类。
 */
@Configuration
@AutoConfigureAfter(RedisAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({RedisConnectionFactory.class, EnableRedisHttpSession.class})
@ConditionalOnProperty(prefix = "spring.session", name = "store-type", havingValue = "redis")
@EnableRedisHttpSession
public class GulimallSessionConfig {

    /**
     * 放大 Cookie 作用域到父域名，使 auth.gulimall.com、gulimall.com 等子域共享同一个 Session。
     */
    @Bean
    @ConditionalOnMissingBean(CookieSerializer.class)
    public CookieSerializer cookieSerializer() {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setDomainName("gulimall.com");
        serializer.setCookieName("GULISESSION");
        return serializer;
    }

    /**
     * Session 数据以 JSON 格式存入 Redis，避免 JDK 序列化要求 Session 中的对象必须实现 Serializable。
     */
    @Bean
    @ConditionalOnMissingBean(name = "springSessionDefaultRedisSerializer")
    public RedisSerializer<Object> springSessionDefaultRedisSerializer() {
        return new GenericJackson2JsonRedisSerializer();
    }

}
