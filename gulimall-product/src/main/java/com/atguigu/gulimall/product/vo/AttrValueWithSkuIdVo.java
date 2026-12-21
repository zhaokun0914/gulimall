package com.atguigu.gulimall.product.vo;

import lombok.Data;
import lombok.ToString;

/**
 * 销售属性值及拥有该值的所有 skuId
 */
@Data
@ToString
public class AttrValueWithSkuIdVo {

    private String attrValue;

    /**
     * 多个 skuId 用逗号拼接
     */
    private String skuIds;
}
