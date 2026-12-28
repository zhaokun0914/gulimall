package com.atguigu.gulimall.product.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.product.entity.SkuInfoEntity;
import com.atguigu.gulimall.product.vo.SkuItemVo;

import java.util.List;
import java.util.Map;

/**
 * sku信息
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 15:20:59
 */
public interface SkuInfoService extends IService<SkuInfoEntity> {

    PageUtils queryPage(Map<String, Object> params);

    PageUtils queryPageByCondition(Map<String, Object> params);

    void saveSkuInfo(SkuInfoEntity skuInfoEntity);

    /**
     * 查询指定 SPU 下的所有 SKU
     */
    List<SkuInfoEntity> getSkusBySpuId(Long spuId);

    /**
     * 根据 skuId 集合批量查询 SKU 信息，用于购物车等场景一次性刷新最新价格
     */
    List<SkuInfoEntity> getSkuInfoListByIds(List<Long> skuIds);

    /**
     * 查询 sku 详情页所需的全部数据（异步编排 + 异常降级）
     */
    SkuItemVo item(Long skuId);
}

