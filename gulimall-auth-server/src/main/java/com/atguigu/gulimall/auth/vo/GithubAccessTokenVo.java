package com.atguigu.gulimall.auth.vo;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * GitHub OAuth 换取 access_token 接口的响应：
 * POST https://github.com/login/oauth/access_token
 */
@Data
public class GithubAccessTokenVo {

    @JSONField(name = "access_token")
    private String accessToken;

    @JSONField(name = "expires_in")
    private Integer expiresIn;

    @JSONField(name = "refresh_token")
    private String refreshToken;

    @JSONField(name = "refresh_token_expires_in")
    private Integer refreshTokenExpiresIn;

    @JSONField(name = "token_type")
    private String tokenType;

    private String scope;

}
