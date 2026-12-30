package com.atguigu.gulimall.order.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 运费信息：包含收货地址与运费
 */
@Data
public class FareVo {

    private MemberAddressVo address;

    private BigDecimal fare;

}
