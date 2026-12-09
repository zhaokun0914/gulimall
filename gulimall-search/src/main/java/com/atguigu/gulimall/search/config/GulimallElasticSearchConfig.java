package com.atguigu.gulimall.search.config;

import org.apache.http.HttpHost;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestClientBuilder;
import org.elasticsearch.client.RestHighLevelClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Elasticsearch 客户端配置。
 *
 * 整合步骤：
 * 1、导入依赖 elasticsearch-rest-high-level-client（版本与服务端一致）
 * 2、编写配置，给容器中注入一个 RestHighLevelClient
 * 3、参照官方 API 使用客户端
 */
@Configuration
public class GulimallElasticSearchConfig {

    /**
     * 官方建议把 RequestOptions 创建成单实例复用。
     * 如 ES 配置了安全认证，可在此统一添加请求头，例如：
     * builder.addHeader("Authorization", "Bearer " + TOKEN);
     */
    public static final RequestOptions COMMON_OPTIONS;

    static {
        RequestOptions.Builder builder = RequestOptions.DEFAULT.toBuilder();
        COMMON_OPTIONS = builder.build();
    }

    /**
     * ES 地址可通过配置覆盖，默认指向本机 Docker 暴露的 9200 端口。
     */
    @Value("${elasticsearch.host:localhost}")
    private String host;

    @Value("${elasticsearch.port:9200}")
    private int port;

    @Bean
    public RestHighLevelClient esRestClient() {
        RestClientBuilder builder = RestClient.builder(new HttpHost(host, port, "http"));
        return new RestHighLevelClient(builder);
    }

}
