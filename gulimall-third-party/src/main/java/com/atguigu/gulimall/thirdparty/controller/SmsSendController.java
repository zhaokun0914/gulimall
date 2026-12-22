package com.atguigu.gulimall.thirdparty.controller;

import com.atguigu.common.utils.R;
import com.atguigu.gulimall.thirdparty.component.SmsComponent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 短信发送控制器，提供给其他服务（认证中心）远程调用。
 */
@RestController
public class SmsSendController {

    @Autowired
    SmsComponent smsComponent;

    /**
     * 发送短信验证码，供认证服务通过 Feign 调用。
     *
     * @param phone 手机号
     * @param code  验证码
     */
    @PostMapping("/sms/sendCode")
    public R sendCode(@RequestParam("phone") String phone, @RequestParam("code") String code) {
        smsComponent.sendCode(phone, code);
        return R.ok();
    }

}
