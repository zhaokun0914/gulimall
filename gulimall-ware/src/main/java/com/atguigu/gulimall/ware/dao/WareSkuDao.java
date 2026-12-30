package com.atguigu.gulimall.ware.dao;

import com.atguigu.common.to.SkuHasStockVo;
import com.atguigu.gulimall.ware.entity.WareSkuEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商品库存
 * 
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 20:59:58
 */
@Mapper
public interface WareSkuDao extends BaseMapper<WareSkuEntity> {

    /**
     * 增加库存
     */
    void addStock(@Param("skuId") Long skuId, @Param("wareId") Long wareId, @Param("skuNum") Integer skuNum);

    /**
     * 查询某个 sku 的可用库存（各仓库库存之和减去锁定库存）
     */
    Long getSkuStock(@Param("skuId") Long skuId);

    /**
     * 批量查询多个 sku 是否有库存，避免循环查询数据库
     */
    List<SkuHasStockVo> getSkuHasStock(@Param("skuIds") List<Long> skuIds);

    /**
     * 查询某个 sku 在哪些仓库有可用库存（stock - stock_locked > 0）
     */
    List<Long> listWareIdHasSkuStock(@Param("skuId") Long skuId);

    /**
     * 锁定某个仓库的库存：可用库存足够时增加锁定库存并返回受影响行数
     */
    int lockSkuStock(@Param("skuId") Long skuId, @Param("wareId") Long wareId, @Param("num") Integer num);

}
