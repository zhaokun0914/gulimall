package com.atguigu.gulimall.thirdparty.component;

import com.atguigu.gulimall.thirdparty.util.HttpUtils;
import lombok.Data;
import org.apache.http.HttpResponse;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 短信验证码组件。
 *
 * 通过阿里云云市场的短信 API 发送验证码，host、path、appcode 等从配置中心读取。
 */
@ConfigurationProperties(prefix = "spring.cloud.alicloud.sms")
@Data
@Component
public class SmsComponent {

    // 服务地址
    private String host;
    // 请求路径
    private String path;
    // 请求方式
    private String method;
    // appcode
    private String appcode;

    public void sendCode(String phone, String code) {
        Map<String, String> headers = new HashMap<String, String>();
        // 最后在 header 中的格式（中间是英文空格）为 Authorization:APPCODE xxxx
        headers.put("Authorization", "APPCODE " + appcode);

        Map<String, String> querys = new HashMap<>();
        Map<String, String> bodys = new HashMap<>();
        bodys.put("content", "code:" + code);
        bodys.put("phone_number", phone);
        bodys.put("template_id", "TPL_0000");

        try {
            HttpResponse response = HttpUtils.doPost(host, path, method, headers, querys, bodys);
            System.out.println(response.toString());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
