package com.atguigu.gulimall.product.vo;

import lombok.Data;
import lombok.ToString;

/**
 * spu 的一个销售属性：属性名及所有可选值
 */
@Data
@ToString
public class SkuItemSaleAttrVo {

    private Long attrId;

    private String attrName;

    /**
     * 该销售属性的所有可选值，多个值用逗号拼接
     */
    private String attrValues;
}
