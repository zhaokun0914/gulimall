package com.atguigu.gulimall.product.service;

import com.atguigu.gulimall.product.entity.SpuInfoDescEntity;
import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.product.entity.SpuInfoEntity;
import com.atguigu.gulimall.product.vo.SpuSaveVo;

import java.util.Map;

/**
 * spu信息
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 15:20:59
 */
public interface SpuInfoService extends IService<SpuInfoEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * SPU 检索：按关键字、状态、品牌、分类组合条件分页查询
     */
    PageUtils queryPageByCondition(Map<String, Object> params);

    /**
     * 保存商品（SPU + SKU）完整信息
     */
    void saveSpuInfo(SpuSaveVo vo);

    void saveBaseSpuInfo(SpuInfoEntity infoEntity);

    /**
     * 商品上架：构造 SKU 的 ES 基本数据
     */
    void up(Long spuId);

    /**
     * 根据 skuId 查询所属的 SPU 信息
     */
    SpuInfoEntity getSpuBySkuId(Long skuId);
}

