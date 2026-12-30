package com.atguigu.gulimall.order.vo;

import lombok.Data;

import java.util.List;

/**
 * 远程锁定库存的请求数据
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
