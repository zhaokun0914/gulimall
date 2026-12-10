package com.atguigu.common.to;

import lombok.Data;

/**
 * SKU 库存状态（库存服务远程调用返回）
 */
@Data
public class SkuHasStockVo {
    private Long skuId;
    private Boolean hasStock;
}
