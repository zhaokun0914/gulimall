package com.atguigu.gulimall.auth.controller;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.constant.AuthServerConstant;
import com.atguigu.common.constant.SocialLoginSourceConstant;
import com.atguigu.common.to.SocialUser;
import com.atguigu.common.utils.HttpUtils;
import com.atguigu.common.utils.R;
import com.atguigu.common.vo.MemberRespVo;
import com.atguigu.gulimall.auth.config.OauthProperties;
import com.atguigu.gulimall.auth.feign.MemberFeignService;
import com.atguigu.gulimall.auth.vo.GithubAccessTokenVo;
import com.atguigu.gulimall.auth.vo.GithubUserVo;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.apache.http.util.EntityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import javax.servlet.http.HttpSession;
import java.util.HashMap;
import java.util.Map;

/**
 * 社交登录回调处理。
 */
@Slf4j
@Controller
public class OAuth2Controller {

    @Autowired
    MemberFeignService memberFeignService;

    @Autowired
    OauthProperties oauthProperties;

    /**
     * 微博授权成功后的回调：用 code 换取 access_token，再调用会员服务完成社交登录。
     *
     * client_id / client_secret 从 Nacos 配置中心读取，
     * redirect_uri 必须与微博后台配置的授权回调页一致。
     */
    @GetMapping("/oauth2.0/weibo/success")
    public String weibo(@RequestParam("code") String code, HttpSession session) throws Exception {
        Map<String, String> bodys = new HashMap<>();
        bodys.put("client_id", oauthProperties.getWeibo().getClientId());
        bodys.put("client_secret", oauthProperties.getWeibo().getClientSecret());
        bodys.put("grant_type", "authorization_code");
        bodys.put("redirect_uri", "http://auth.gulimall.com/oauth2.0/weibo/success");
        bodys.put("code", code);

        // 1、根据授权码换取 access_token
        HttpResponse response = HttpUtils.doPost("https://api.weibo.com", "/oauth2/access_token",
                "post", new HashMap<>(), new HashMap<>(), bodys);
        if (response.getStatusLine().getStatusCode() == 200) {
            String json = EntityUtils.toString(response.getEntity());
            SocialUser socialUser = JSON.parseObject(json, SocialUser.class);
            socialUser.setSourceType(SocialLoginSourceConstant.WEIBO);
            return doSocialLogin(socialUser, session);
        }

        return "redirect:http://auth.gulimall.com/login.html";
    }

    /**
     * GitHub 授权成功后的回调：用 code 换取 access_token，
     * 再查询 GitHub 用户 id 作为社交用户唯一标识，最后调用会员服务完成登录。
     *
     * client_id / client_secret 从 Nacos 配置中心读取，
     * redirect_uri 必须与 OAuth App 中配置的回调地址一致。
     */
    @GetMapping("/oauth2.0/github/success")
    public String github(@RequestParam("code") String code, HttpSession session) throws Exception {
        Map<String, String> bodys = new HashMap<>();
        bodys.put("client_id", oauthProperties.getGithub().getClientId());
        bodys.put("client_secret", oauthProperties.getGithub().getClientSecret());
        bodys.put("code", code);
        bodys.put("redirect_uri", "http://auth.gulimall.com/oauth2.0/github/success");

        Map<String, String> headers = new HashMap<>();
        headers.put("Accept", "application/json");
        headers.put("User-Agent", "gulimall");

        // 1、根据授权码换取 access_token
        HttpResponse response = HttpUtils.doPost("https://github.com", "/login/oauth/access_token",
                "post", headers, new HashMap<>(), bodys);
        if (response.getStatusLine().getStatusCode() == 200) {
            GithubAccessTokenVo token = JSON.parseObject(EntityUtils.toString(response.getEntity()),
                    GithubAccessTokenVo.class);
            if (!StringUtils.isEmpty(token.getAccessToken())) {
                // 2、用 access_token 获取当前 GitHub 用户，取 id 作为社交用户 uid
                Map<String, String> userHeaders = new HashMap<>();
                userHeaders.put("Authorization", "token " + token.getAccessToken());
                userHeaders.put("Accept", "application/vnd.github.v3+json");
                userHeaders.put("User-Agent", "gulimall");
                HttpResponse userResponse = HttpUtils.doGet("https://api.github.com", "/user",
                        "get", userHeaders, new HashMap<>());
                if (userResponse.getStatusLine().getStatusCode() == 200) {
                    GithubUserVo githubUser = JSON.parseObject(EntityUtils.toString(userResponse.getEntity()),
                            GithubUserVo.class);
                    // 转换为会员服务通用的社交登录参数
                    SocialUser socialUser = new SocialUser();
                    socialUser.setUid(String.valueOf(githubUser.getId()));
                    socialUser.setAccess_token(token.getAccessToken());
                    socialUser.setNickname(githubUser.getName() != null ? githubUser.getName() : githubUser.getLogin());
                    socialUser.setSourceType(SocialLoginSourceConstant.GITHUB);
                    if (token.getExpiresIn() != null) {
                        socialUser.setExpires_in(token.getExpiresIn());
                    }
                    return doSocialLogin(socialUser, session);
                }
            }
        }

        return "redirect:http://auth.gulimall.com/login.html";
    }

    /**
     * 调用会员服务完成社交登录，成功后将用户信息写入 Session 并跳回商城首页。
     */
    private String doSocialLogin(SocialUser socialUser, HttpSession session) {
        R oauthLogin = memberFeignService.oauthLogin(socialUser);
        if (oauthLogin.getCode() == 0) {
            MemberRespVo member = oauthLogin.getData(new TypeReference<MemberRespVo>() {});
            log.info("登录成功：用户信息：{}", member);
            session.setAttribute(AuthServerConstant.LOGIN_USER, member);
            return "redirect:http://gulimall.com";
        }
        return "redirect:http://auth.gulimall.com/login.html";
    }

}
