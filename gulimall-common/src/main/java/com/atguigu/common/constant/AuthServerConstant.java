package com.atguigu.common.constant;

/**
 * 认证服务相关常量。
 */
public class AuthServerConstant {

    /**
     * 短信验证码在 Redis 中的 key 前缀，拼接手机号后作为完整 key。
     */
    public static final String SMS_CODE_CACHE_PREFIX = "sms:code:";

    /**
     * 短信验证码发送次数在 Redis 中的 key 前缀，拼接手机号后作为完整 key。
     */
    public static final String SMS_CODE_COUNT_CACHE_PREFIX = "sms:code:count:";

    /**
     * Session 中保存登录用户信息的 key。
     */
    public static final String LOGIN_USER = "loginUser";

}
