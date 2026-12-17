package com.atguigu.gulimall.search.vo;

import lombok.Data;

/**
 * 商品服务 /product/attr/info/{attrId} 返回的属性详情（只取面包屑需要的字段）。
 * 不直接依赖商品服务的 VO，避免 search 模块耦合 product 模块。
 */
@Data
public class AttrResponseVo {
    private Long attrId;
    private String attrName;
}
