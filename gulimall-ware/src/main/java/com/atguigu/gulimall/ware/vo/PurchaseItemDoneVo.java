package com.atguigu.gulimall.ware.vo;

import lombok.Data;

/**
 * 完成采购时的采购项
 */
@Data
public class PurchaseItemDoneVo {

    private Long itemId;
    private Integer status;
    private String reason;
}
