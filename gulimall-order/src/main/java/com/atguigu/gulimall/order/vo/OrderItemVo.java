package com.atguigu.gulimall.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单确认页中的购物项模型。
 */
@Data
public class OrderItemVo {

    /**
     * 商品 skuId
     */
    private Long skuId;

    /**
     * 是否被选中，默认选中
     */
    private Boolean check = true;

    /**
     * 商品标题
     */
    private String title;

    /**
     * 商品默认图片
     */
    private String image;

    /**
     * 商品套餐属性（销售属性组合）
     */
    private List<String> skuAttrValues;

    /**
     * 商品单价
     */
    private BigDecimal price;

    /**
     * 商品数量
     */
    private Integer count;

    /**
     * 商品总价
     */
    private BigDecimal totalPrice;

    /**
     * 商品重量（kg）
     */
    private BigDecimal weight = new BigDecimal("0.085");

}
