package com.atguigu.gulimall.member.vo;

import lombok.Data;

/**
 * 会员注册接收的数据。
 */
@Data
public class MemberRegistVo {

    /**
     * 用户名
     */
    private String userName;

    /**
     * 密码
     */
    private String password;

    /**
     * 手机号
     */
    private String phone;

}
