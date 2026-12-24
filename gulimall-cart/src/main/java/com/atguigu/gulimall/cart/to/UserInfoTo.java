package com.atguigu.gulimall.cart.to;

import lombok.Data;

/**
 * 购物车当前访问用户的身份信息，由拦截器放入 ThreadLocal。
 */
@Data
public class UserInfoTo {

    /**
     * 登录用户的 id，未登录时为 null
     */
    private Long userId;

    /**
     * 临时用户标识（Cookie 中的 user-key）
     */
    private String userKey;

    /**
     * 浏览器是否已有 user-key
     */
    private Boolean tempUser = false;

}
