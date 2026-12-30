package com.atguigu.gulimall.order.vo;

import com.atguigu.gulimall.order.entity.OrderEntity;
import lombok.Data;

/**
 * 订单提交响应结果。
 */
@Data
public class SubmitOrderResponseVo {

    /**
     * 提交成功后生成的订单
     */
    private OrderEntity order;

    /**
     * 错误状态码：0 成功；1 防重令牌校验失败；2 商品价格发生变化；3 商品库存不足
     */
    private Integer code;

}
