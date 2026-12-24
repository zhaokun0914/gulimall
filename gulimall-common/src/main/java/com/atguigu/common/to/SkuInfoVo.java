package com.atguigu.common.to;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * SKU 基本信息（购物车服务远程调用商品服务返回）
 */
@Data
public class SkuInfoVo implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long skuId;

    private Long spuId;

    private String skuName;

    private String skuDesc;

    private Long catalogId;

    private Long brandId;

    /**
     * 默认图片
     */
    private String skuDefaultImg;

    /**
     * 标题
     */
    private String skuTitle;

    private String skuSubtitle;

    private BigDecimal price;

    private Long saleCount;

}
