package com.atguigu.gulimall.member.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.atguigu.common.constant.SocialLoginSourceConstant;
import com.atguigu.common.to.SocialUser;
import com.atguigu.common.utils.HttpUtils;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import com.atguigu.gulimall.member.dao.MemberDao;
import com.atguigu.gulimall.member.dao.MemberLevelDao;
import com.atguigu.gulimall.member.entity.MemberEntity;
import com.atguigu.gulimall.member.entity.MemberLevelEntity;
import com.atguigu.gulimall.member.exception.PhoneExistException;
import com.atguigu.gulimall.member.exception.UserNameExistException;
import com.atguigu.gulimall.member.service.MemberService;
import com.atguigu.gulimall.member.vo.MemberLoginVo;
import com.atguigu.gulimall.member.vo.MemberRegistVo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;


@Slf4j
@Service("memberService")
public class MemberServiceImpl extends ServiceImpl<MemberDao, MemberEntity> implements MemberService {

    @Autowired
    private MemberLevelDao memberLevelDao;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<MemberEntity> page = this.page(
                new Query<MemberEntity>().getPage(params),
                new QueryWrapper<MemberEntity>()
        );

        return new PageUtils(page);
    }

    @Override
    public void regist(MemberRegistVo vo) {
        MemberDao memberDao = this.baseMapper;
        MemberEntity memberEntity = new MemberEntity();

        // 设置默认会员等级
        MemberLevelEntity levelEntity = memberLevelDao.getDefaultLevel();
        memberEntity.setLevelId(levelEntity.getId());

        // 检查用户名和手机号是否唯一，不唯一时通过异常通知上层
        checkPhoneUnique(vo.getPhone());
        checkUserNameUnique(vo.getUserName());

        memberEntity.setUsername(vo.getUserName());
        // 默认以用户名作为昵称，保证普通注册用户登录后页面能显示昵称
        memberEntity.setNickname(vo.getUserName());
        memberEntity.setMobile(vo.getPhone());
        // 使用 BCrypt 对密码加盐加密（不可逆），数据库中不保存明文
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        memberEntity.setPassword(passwordEncoder.encode(vo.getPassword()));
        memberEntity.setCreateTime(new Date());

        memberDao.insert(memberEntity);
    }

    @Override
    public void checkPhoneUnique(String phone) throws PhoneExistException {
        Integer mobileCount = this.baseMapper.selectCount(
                new QueryWrapper<MemberEntity>().eq("mobile", phone));
        if (mobileCount > 0) {
            throw new PhoneExistException();
        }
    }

    @Override
    public void checkUserNameUnique(String userName) throws UserNameExistException {
        Integer usernameCount = this.baseMapper.selectCount(
                new QueryWrapper<MemberEntity>().eq("username", userName));
        if (usernameCount > 0) {
            throw new UserNameExistException();
        }
    }

    @Override
    public MemberEntity login(MemberLoginVo vo) {
        MemberEntity entity = this.baseMapper.selectOne(
                new QueryWrapper<MemberEntity>()
                        .eq("username", vo.getLoginacct())
                        .or()
                        .eq("mobile", vo.getLoginacct()));
        if (entity == null) {
            return null;
        }

        // 使用 BCrypt 校验输入的密码与数据库中加盐加密后的密码是否一致
        BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
        return passwordEncoder.matches(vo.getPassword(), entity.getPassword()) ? entity : null;
    }

    @Override
    public MemberEntity login(SocialUser socialUser) {
        String uid = socialUser.getUid();
        MemberDao memberDao = this.baseMapper;

        // 1、根据社交用户 uid 判断是否已关联过本系统会员
        MemberEntity memberEntity = memberDao.selectOne(
                new QueryWrapper<MemberEntity>().eq("social_uid", uid)
                        .eq("source_type", socialUser.getSourceType()));
        if (memberEntity != null) {
            // 已关联：更新 access_token 与过期时间
            MemberEntity update = new MemberEntity();
            update.setId(memberEntity.getId());
            update.setAccessToken(socialUser.getAccess_token());
            update.setExpiresIn(socialUser.getExpires_in());
            memberDao.updateById(update);

            memberEntity.setAccessToken(socialUser.getAccess_token());
            memberEntity.setExpiresIn(socialUser.getExpires_in());
            return memberEntity;
        }

        // 2、首次登录：自动注册会员并关联社交账号
        MemberEntity regist = new MemberEntity();
        // 设置默认会员等级
        MemberLevelEntity levelEntity = memberLevelDao.getDefaultLevel();
        regist.setLevelId(levelEntity.getId());
        Integer sourceType = socialUser.getSourceType();
        regist.setSourceType(sourceType);
        if (SocialLoginSourceConstant.GITHUB.equals(sourceType)) {
            // GitHub 用户信息已在认证服务回调中取到，无需再调用其开放接口
            regist.setNickname(socialUser.getNickname());
        } else if (SocialLoginSourceConstant.WEIBO.equals(sourceType)) {
            // 微博需凭 access_token 调用用户信息接口获取昵称、性别
            try {
                Map<String, String> query = new HashMap<>();
                query.put("access_token", socialUser.getAccess_token());
                query.put("uid", uid);
                HttpResponse response = HttpUtils.doGet("https://api.weibo.com", "/2/users/show.json",
                        "get", new HashMap<>(), query);
                if (response.getStatusLine().getStatusCode() == 200) {
                    String json = EntityUtils.toString(response.getEntity());
                    JSONObject jsonObject = JSON.parseObject(json);
                    regist.setNickname(jsonObject.getString("name"));
                    String gender = jsonObject.getString("gender");
                    regist.setGender("m".equals(gender) ? 1 : 0);
                }
            } catch (Exception e) {
                log.warn("获取微博用户信息失败，社交用户 uid：{}", uid, e);
            }
        }
        regist.setSocialUid(uid);
        regist.setAccessToken(socialUser.getAccess_token());
        regist.setExpiresIn(socialUser.getExpires_in());
        regist.setCreateTime(new Date());
        memberDao.insert(regist);
        return regist;
    }

}