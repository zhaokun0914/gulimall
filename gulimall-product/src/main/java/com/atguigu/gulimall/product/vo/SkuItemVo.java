package com.atguigu.gulimall.product.vo;

import com.atguigu.gulimall.product.entity.SkuImagesEntity;
import com.atguigu.gulimall.product.entity.SkuInfoEntity;
import com.atguigu.gulimall.product.entity.SpuInfoDescEntity;
import lombok.Data;
import lombok.ToString;

import java.util.List;

/**
 * 商品详情页所需数据的统一模型
 */
@Data
@ToString
public class SkuItemVo {

    /**
     * 1、sku 基本信息：pms_sku_info
     */
    private SkuInfoEntity info;

    /**
     * 是否有货，默认有货
     */
    private boolean hasStock = true;

    /**
     * 2、sku 的图片信息：pms_sku_images
     */
    private List<SkuImagesEntity> images;

    /**
     * 3、spu 的销售属性组合（当前 spu 下所有 sku 的组合信息）
     */
    private List<SkuItemSaleAttrVo> saleAttr;

    /**
     * 4、spu 的介绍：pms_spu_info_desc
     */
    private SpuInfoDescEntity desc;

    /**
     * 5、spu 的规格参数信息，按属性分组展示
     */
    private List<SpuItemAttrGroupVo> groupAttrs;

    /**
     * 一个销售属性：属性名 + 所有可选值
     */
    @Data
    @ToString
    public static class SkuItemSaleAttrVo {
        private Long attrId;
        private String attrName;
        private List<String> attrValues;
    }

    /**
     * 一个规格参数分组：分组名 + 组下的所有基本属性
     */
    @Data
    @ToString
    public static class SpuItemAttrGroupVo {
        private String groupName;
        private List<SpuBaseAttrVo> attrs;
    }

    /**
     * 规格参数的基本属性：属性名 + 属性值
     */
    @Data
    @ToString
    public static class SpuBaseAttrVo {
        private String attrName;
        private String attrValue;
    }
}
