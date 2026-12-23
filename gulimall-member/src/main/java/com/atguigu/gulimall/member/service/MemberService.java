package com.atguigu.gulimall.member.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.to.SocialUser;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.member.entity.MemberEntity;
import com.atguigu.gulimall.member.exception.PhoneExistException;
import com.atguigu.gulimall.member.exception.UserNameExistException;
import com.atguigu.gulimall.member.vo.MemberLoginVo;
import com.atguigu.gulimall.member.vo.MemberRegistVo;

import java.util.Map;

/**
 * 会员
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 20:37:52
 */
public interface MemberService extends IService<MemberEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 会员注册
     */
    void regist(MemberRegistVo vo);

    /**
     * 检查手机号是否唯一，不唯一抛出 PhoneExistException
     */
    void checkPhoneUnique(String phone) throws PhoneExistException;

    /**
     * 检查用户名是否唯一，不唯一抛出 UserNameExistException
     */
    void checkUserNameUnique(String userName) throws UserNameExistException;

    /**
     * 会员登录，账号可以是用户名或手机号，账号密码不匹配返回 null
     */
    MemberEntity login(MemberLoginVo vo);

    /**
     * 社交登录：已关联的社交用户更新令牌，首次登录则自动注册会员
     */
    MemberEntity login(SocialUser socialUser);
}

