package com.atguigu.common.vo;

import lombok.Data;

import java.util.Date;

/**
 * 登录成功后放入 Session 的会员信息，不包含密码。
 */
@Data
public class MemberRespVo {

    private Long id;
    private Long levelId;
    private String username;
    private String nickname;
    private String mobile;
    private String email;
    private String header;
    private Integer gender;
    private Date birth;
    private String city;
    private String job;
    private String sign;
    private Integer sourceType;
    private Integer integration;
    private Integer growth;
    private Integer status;
    private Date createTime;

    private String accessToken;
    private Long expiresIn;
    private String socialUid;

}
