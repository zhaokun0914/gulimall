package com.atguigu.gulimall.ware.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.to.SkuHasStockVo;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.ware.entity.WareSkuEntity;
import com.atguigu.gulimall.ware.vo.WareSkuLockVo;

import java.util.List;
import java.util.Map;

/**
 * 商品库存
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 20:59:58
 */
public interface WareSkuService extends IService<WareSkuEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 增加库存
     */
    void addStock(Long skuId, Long wareId, Integer skuNum);

    /**
     * 查询 sku 是否有库存
     */
    List<SkuHasStockVo> getSkuHasStock(List<Long> skuIds);

    /**
     * 锁定订单所需库存
     *
     * @return
     */
    Boolean orderLockStock(WareSkuLockVo vo);
}

