package com.atguigu.common.constant;

/**
 * 购物车相关常量。
 */
public class CartConstant {

    /**
     * 临时用户身份标识的 Cookie 名称
     */
    public static final String TEMP_USER_COOKIE_NAME = "user-key";

    /**
     * 临时用户 Cookie 的有效期（30 天，单位：秒）
     */
    public static final int TEMP_USER_COOKIE_TIMEOUT = 60 * 60 * 24 * 30;

    /**
     * Redis 中购物车 key 的前缀，拼接用户 id 或 user-key 后作为完整 key
     */
    public static final String CART_PREFIX = "gulimall:cart:";

}
