package com.atguigu.gulimall.search.vo;

import lombok.Data;

/**
 * 商品服务 /product/brand/infos 返回的品牌信息（只取面包屑所需字段）。
 * 注意品牌名字段为 name，与商品服务 BrandEntity 一致。
 */
@Data
public class BrandVo {
    private Long brandId;
    private String name;
}
