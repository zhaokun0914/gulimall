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

    /**
     * 社交平台昵称（GitHub 等无需再调开放接口获取用户信息时可直接携带）
     */
    private String nickname;

    /**
     * 社交登录渠道，见 {@link com.atguigu.common.constant.SocialLoginSourceConstant}
     */
    private Integer sourceType;

}
