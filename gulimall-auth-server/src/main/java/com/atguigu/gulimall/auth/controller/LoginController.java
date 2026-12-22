package com.atguigu.gulimall.auth.controller;

import com.atguigu.common.constant.AuthServerConstant;
import com.atguigu.common.exception.BizCodeEnume;
import com.atguigu.common.utils.R;
import com.atguigu.gulimall.auth.feign.ThirdPartFeignService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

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
    StringRedisTemplate stringRedisTemplate;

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

}
