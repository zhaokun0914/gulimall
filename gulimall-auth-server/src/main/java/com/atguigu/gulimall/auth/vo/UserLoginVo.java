package com.atguigu.gulimall.auth.vo;

import lombok.Data;

/**
 * 用户登录提交的数据。
 */
@Data
public class UserLoginVo {

    /**
     * 登录账号（用户名或手机号）
     */
    private String loginacct;

    /**
     * 密码
     */
    private String password;

}
