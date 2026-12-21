package com.atguigu.gulimall.product.vo;

import lombok.Data;
import lombok.ToString;

import java.util.List;

/**
 * spu 的一个销售属性：属性名及所有可选值
 */
@Data
@ToString
public class SkuItemSaleAttrVo {

    private Long attrId;

    private String attrName;

    /**
     * 每个可选值及其对应的 skuId 集合
     */
    private List<AttrValueWithSkuIdVo> attrValues;
}
