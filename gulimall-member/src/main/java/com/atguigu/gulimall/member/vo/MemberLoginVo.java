package com.atguigu.gulimall.member.vo;

import lombok.Data;

/**
 * 会员登录接收的数据。
 */
@Data
public class MemberLoginVo {

    /**
     * 登录账号（用户名或手机号）
     */
    private String loginacct;

    /**
     * 密码
     */
    private String password;

}
