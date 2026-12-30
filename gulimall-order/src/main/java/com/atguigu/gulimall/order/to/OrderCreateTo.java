package com.atguigu.gulimall.order.to;

import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.entity.OrderItemEntity;
import lombok.Data;

import java.util.List;

/**
 * 创建订单的中间数据传输对象：订单基本信息与订单项集合。
 */
@Data
public class OrderCreateTo {

    /**
     * 订单基本信息
     */
    private OrderEntity order;

    /**
     * 订单项集合
     */
    private List<OrderItemEntity> orderItems;

}
