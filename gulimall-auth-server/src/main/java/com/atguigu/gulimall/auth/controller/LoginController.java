package com.atguigu.gulimall.auth.controller;

import com.alibaba.fastjson.TypeReference;
import com.atguigu.common.constant.AuthServerConstant;
import com.atguigu.common.exception.BizCodeEnume;
import com.atguigu.common.utils.R;
import com.atguigu.common.vo.MemberRespVo;
import com.atguigu.gulimall.auth.config.OauthProperties;
import com.atguigu.gulimall.auth.feign.MemberFeignService;
import com.atguigu.gulimall.auth.feign.ThirdPartFeignService;
import com.atguigu.gulimall.auth.vo.UserLoginVo;
import com.atguigu.gulimall.auth.vo.UserRegistVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import javax.validation.Valid;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 认证服务控制器。
 *
 * 页面跳转由 {@link com.atguigu.gulimall.auth.config.GulimallWebConfig} 的视图映射完成，
 * 这里放登录、注册等带业务逻辑的接口。
 */
@Controller
public class LoginController {

    @Autowired
    ThirdPartFeignService thirdPartFeignService;

    @Autowired
    MemberFeignService memberFeignService;

    @Autowired
    StringRedisTemplate stringRedisTemplate;

    @Autowired
    OauthProperties oauthProperties;

    /**
     * 登录页：已登录直接跳回商城首页，否则将 GitHub / 微博应用的 Client ID 传入模板。
     */
    @GetMapping({"/", "/login.html"})
    public String loginPage(Model model, HttpSession session) {
        if (session.getAttribute(AuthServerConstant.LOGIN_USER) != null) {
            return "redirect:http://gulimall.com";
        }
        model.addAttribute("githubClientId", oauthProperties.getGithub().getClientId());
        model.addAttribute("weiboClientId", oauthProperties.getWeibo().getClientId());
        return "login";
    }

    /**
     * 发送短信验证码，带 60 秒防刷与 5 分钟最多 3 次校验。
     *
     * Redis 中 key 为手机号，value 为“验证码_发送时间戳”，验证码 10 分钟有效。
     * 若距上次发送不足 60 秒，或 5 分钟内发送已达 3 次，则直接返回错误。
     */
    @ResponseBody
    @PostMapping("/sms/sendCode")
    public R sendCode(@RequestParam("phone") String phone) {
        // 1、接口防刷：60 秒内不能重复发送
        String redisCode = stringRedisTemplate.opsForValue()
                .get(AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone);
        if (!StringUtils.isEmpty(redisCode)) {
            long currentTime = Long.parseLong(redisCode.split("_")[1]);
            if (System.currentTimeMillis() - currentTime < 60000) {
                return R.error(BizCodeEnume.SMS_CODE_EXCEPTION.getCode(),
                        BizCodeEnume.SMS_CODE_EXCEPTION.getMsg());
            }
        }

        // 2、频率限制：同一手机号 5 分钟内最多发送 3 次
        String countKey = AuthServerConstant.SMS_CODE_COUNT_CACHE_PREFIX + phone;
        Long sendCount = stringRedisTemplate.opsForValue().increment(countKey);
        if (sendCount != null && sendCount == 1) {
            stringRedisTemplate.expire(countKey, 5, TimeUnit.MINUTES);
        }
        if (sendCount != null && sendCount > 3) {
            return R.error(BizCodeEnume.SMS_CODE_EXCEPTION.getCode(),
                    BizCodeEnume.SMS_CODE_EXCEPTION.getMsg());
        }

        // 3、生成验证码并以 code_时间戳 存入 Redis，10 分钟有效
        String code = UUID.randomUUID().toString().substring(0, 5);
        String codeAndTime = code + "_" + System.currentTimeMillis();
        stringRedisTemplate.opsForValue()
                .set(AuthServerConstant.SMS_CODE_CACHE_PREFIX + phone, codeAndTime, 10, TimeUnit.MINUTES);

        // 4、远程调用第三方服务发送短信
        thirdPartFeignService.sendCode(phone, code);

        return R.ok();
    }

    /**
     * 处理注册表单提交。
     *
     * 数据校验不通过时将错误信息放入 flash 属性并重定向回注册页；
     * 这里使用重定向而不是转发，避免表单 POST 转发到只接受 GET 的 /reg.html 报错，
     * 同时避免用户刷新页面时重复提交表单。
     */
    @PostMapping("/regist")
    public String regist(@Valid UserRegistVo vo, BindingResult result, RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            Map<String, String> errors = result.getFieldErrors().stream()
                    .collect(Collectors.toMap(FieldError::getField, FieldError::getDefaultMessage));
            redirectAttributes.addFlashAttribute("errors", errors);
            return "redirect:http://auth.gulimall.com/reg.html";
        }

        // 校验短信验证码
        String code = vo.getCode();
        String redisCode = stringRedisTemplate.opsForValue()
                .get(AuthServerConstant.SMS_CODE_CACHE_PREFIX + vo.getPhone());
        if (!StringUtils.isEmpty(redisCode)) {
            if (code.equals(redisCode.split("_")[0])) {
                // 验证码通过后立即删除，令牌只能使用一次
                stringRedisTemplate.delete(AuthServerConstant.SMS_CODE_CACHE_PREFIX + vo.getPhone());
                // 验证码通过，远程调用会员服务完成注册
                R r = memberFeignService.regist(vo);
                if (r.getCode() == 0) {
                    // 注册成功，重定向到登录页
                    return "redirect:http://auth.gulimall.com/login.html";
                }
                // 注册失败（用户名或手机号已存在），将错误信息带回注册页展示
                Map<String, String> errors = new HashMap<>();
                errors.put("msg", (String) r.get("msg"));
                redirectAttributes.addFlashAttribute("errors", errors);
                return "redirect:http://auth.gulimall.com/reg.html";
            }
        }

        Map<String, String> errors = new HashMap<>();
        errors.put("code", "验证码错误");
        redirectAttributes.addFlashAttribute("errors", errors);
        return "redirect:http://auth.gulimall.com/reg.html";
    }

    /**
     * 处理登录表单提交。
     *
     * 远程调用会员服务校验账号密码，成功后将会员信息写入共享 Session 并跳转商城首页，
     * 失败将错误信息带回登录页。
     */
    @PostMapping("/login")
    public String login(UserLoginVo vo, RedirectAttributes redirectAttributes, HttpSession session) {
        R r = memberFeignService.login(vo);
        if (r.getCode() == 0) {
            MemberRespVo member = r.getData(new TypeReference<MemberRespVo>() {});
            session.setAttribute(AuthServerConstant.LOGIN_USER, member);
            return "redirect:http://gulimall.com";
        }

        Map<String, String> errors = new HashMap<>();
        errors.put("msg", (String) r.get("msg"));
        redirectAttributes.addFlashAttribute("errors", errors);
        return "redirect:http://auth.gulimall.com/login.html";
    }

}
