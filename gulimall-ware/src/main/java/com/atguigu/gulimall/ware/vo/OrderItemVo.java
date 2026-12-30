package com.atguigu.gulimall.ware.vo;

import lombok.Data;

/**
 * 锁库存时的订单项信息（与订单服务传递的购物项字段对应）
 */
@Data
public class OrderItemVo {

    /**
     * 商品 skuId
     */
    private Long skuId;

    /**
     * 商品标题
     */
    private String title;

    /**
     * 商品数量
     */
    private Integer count;

}
