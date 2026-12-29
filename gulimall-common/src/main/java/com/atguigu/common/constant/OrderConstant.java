package com.atguigu.common.constant;

/**
 * 订单相关常量。
 */
public class OrderConstant {

    /**
     * Redis 中订单防重提交令牌的前缀，拼接会员 id 作为完整 key
     */
    public static final String USER_ORDER_TOKEN_PREFIX = "order:token:";
}
