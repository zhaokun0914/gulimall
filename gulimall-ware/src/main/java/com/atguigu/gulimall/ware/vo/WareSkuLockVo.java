package com.atguigu.gulimall.ware.vo;

import lombok.Data;

import java.util.List;

/**
 * 锁定库存请求：订单号与需要锁定的订单项
 */
@Data
public class WareSkuLockVo {

    /**
     * 订单号
     */
    private String orderSn;

    /**
     * 需要锁定的库存信息
     */
    private List<OrderItemVo> locks;

}
