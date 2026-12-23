package com.atguigu.common.to;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * 社交登录用户在第三方平台返回的通用信息（以微博 access_token 接口响应为准）。
 */
@Data
public class SocialUser {

    private String access_token;

    private String remind_in;

    private long expires_in;

    private String uid;

    @JSONField(name = "is_real_name")
    private String isRealName;

}
