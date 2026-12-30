package com.atguigu.common.exception;

/**
 * 错误码和错误信息定义类。
 * 错误码为 5 位数字：前两位表示业务场景，后三位表示错误码。
 * 例如 10001：10-通用，001-参数格式校验失败。
 *
 * 业务场景：
 *  10：通用
 *  11：商品
 *  12：订单
 *  13：购物车
 *  14：物流
 *  15：用户
 */
public enum BizCodeEnume {
    UNKNOW_EXCEPTION(10000, "系统未知异常"),
    VAILD_EXCEPTION(10001, "参数格式校验失败"),
    SMS_CODE_EXCEPTION(10002, "验证码获取频率太高，稍后再试"),
    PRODUCT_UP_EXCEPTION(11001, "商品上架异常"),
    NO_STOCK_EXCEPTION(21000, "商品库存不足"),
    USER_EXIST_EXCEPTION(150001, "用户已存在"),
    PHONE_EXIST_EXCEPTION(150002, "手机号已存在"),
    LOGINACCT_PASSWORD_INVALID_EXCEPTION(150003, "账号密码错误");

    private final int code;
    private final String msg;

    BizCodeEnume(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}
