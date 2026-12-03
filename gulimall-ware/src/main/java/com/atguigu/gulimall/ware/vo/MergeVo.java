package com.atguigu.gulimall.ware.vo;

import lombok.Data;

import java.util.List;

/**
 * 合并采购需求
 */
@Data
public class MergeVo {

    /**
     * 整单id，为 null 时新建采购单
     */
    private Long purchaseId;

    /**
     * 合并项集合
     */
    private List<Long> items;
}
