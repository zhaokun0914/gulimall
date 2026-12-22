package com.atguigu.gulimall.auth.vo;

import lombok.Data;
import org.hibernate.validator.constraints.Length;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Pattern;

/**
 * 用户注册提交的数据。
 */
@Data
public class UserRegistVo {

    /**
     * 用户名
     */
    @NotEmpty(message = "用户名必须填写")
    @Length(min = 4, max = 20, message = "用户名长度必须在4-20个字符之间")
    private String userName;

    /**
     * 密码
     */
    @NotEmpty(message = "密码必须填写")
    @Length(min = 6, max = 20, message = "密码长度必须在6-20个字符之间")
    private String password;

    /**
     * 手机号
     */
    @NotEmpty(message = "手机号必须填写")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 短信验证码
     */
    @NotEmpty(message = "验证码必须填写")
    private String code;

}
