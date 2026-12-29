package com.atguigu.gulimall.order.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单提交表单参数。
 */
@Data
public class OrderSubmitVo {

    /**
     * 选中的收货地址 id
     */
    private Long addrId;

    /**
     * 支付方式
     */
    private Integer payType;

    /**
     * 防重提交令牌
     */
    private String orderToken;

    /**
     * 应付金额
     */
    private BigDecimal payPrice;

    /**
     * 订单备注
     */
    private String note;

}
