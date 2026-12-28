package com.atguigu.gulimall.order.vo;

import lombok.Data;

/**
 * 订单确认页使用的收货地址模型，对应会员服务的收货地址。
 */
@Data
public class MemberAddressVo {

    /**
     * id
     */
    private Long id;

    /**
     * 会员 id
     */
    private Long memberId;

    /**
     * 收货人姓名
     */
    private String name;

    /**
     * 电话
     */
    private String phone;

    /**
     * 邮政编码
     */
    private String postCode;

    /**
     * 省份/直辖市
     */
    private String province;

    /**
     * 城市
     */
    private String city;

    /**
     * 区
     */
    private String region;

    /**
     * 详细地址(街道)
     */
    private String detailAddress;

    /**
     * 省市区代码
     */
    private String areacode;

    /**
     * 是否默认
     */
    private Integer defaultStatus;

}
