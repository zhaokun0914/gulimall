package com.atguigu.gulimall.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 社交登录 OAuth 应用配置，对应 Nacos 中的 oauth.github.* / oauth.weibo.*。
 */
@Data
@Component
@ConfigurationProperties(prefix = "oauth")
public class OauthProperties {

    private Github github = new Github();

    private Weibo weibo = new Weibo();

    @Data
    public static class Github {
        private String clientId;
        private String clientSecret;
    }

    @Data
    public static class Weibo {
        private String clientId;
        private String clientSecret;
    }

}
