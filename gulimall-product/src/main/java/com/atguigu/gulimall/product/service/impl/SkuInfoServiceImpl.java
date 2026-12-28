package com.atguigu.gulimall.product.service.impl;

import com.atguigu.common.exception.RRException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import org.springframework.util.StringUtils;

import com.atguigu.gulimall.product.dao.SkuInfoDao;
import com.atguigu.gulimall.product.entity.SkuImagesEntity;
import com.atguigu.gulimall.product.entity.SkuInfoEntity;
import com.atguigu.gulimall.product.entity.SpuInfoDescEntity;
import com.atguigu.gulimall.product.service.AttrGroupService;
import com.atguigu.gulimall.product.service.SkuImagesService;
import com.atguigu.gulimall.product.service.SkuInfoService;
import com.atguigu.gulimall.product.service.SkuSaleAttrValueService;
import com.atguigu.gulimall.product.service.SpuInfoDescService;
import com.atguigu.gulimall.product.vo.SkuItemSaleAttrVo;
import com.atguigu.gulimall.product.vo.SkuItemVo;
import com.atguigu.gulimall.product.vo.SpuItemAttrGroupVo;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Slf4j
@Service("skuInfoService")
public class SkuInfoServiceImpl extends ServiceImpl<SkuInfoDao, SkuInfoEntity> implements SkuInfoService {

    /**
     * 商品详情聚合查询的超时时间（秒），避免慢查询或线程池耗尽时无限阻塞请求线程
     */
    private static final long ITEM_TIMEOUT_SECONDS = 2;

    @Autowired
    private SkuImagesService skuImagesService;

    @Autowired
    private SkuSaleAttrValueService skuSaleAttrValueService;

    @Autowired
    private SpuInfoDescService spuInfoDescService;

    @Autowired
    private AttrGroupService attrGroupService;

    @Autowired
    private ThreadPoolExecutor threadPoolExecutor;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<SkuInfoEntity> page = this.page(
                new Query<SkuInfoEntity>().getPage(params),
                new QueryWrapper<SkuInfoEntity>()
        );

        return new PageUtils(page);
    }

    /**
     * SKU 检索：按关键字、分类、品牌、价格区间组合条件分页查询
     */
    @Override
    public PageUtils queryPageByCondition(Map<String, Object> params) {
        QueryWrapper<SkuInfoEntity> queryWrapper = new QueryWrapper<>();

        // 关键字：sku_id 精确匹配 或 sku_name 模糊匹配，必须用 and 括号包起来
        String key = (String) params.get("key");
        if (!StringUtils.isEmpty(key)) {
            queryWrapper.and(w -> {
                w.eq("sku_id", key).or().like("sku_name", key);
            });
        }

        // 三级分类，排除 "0"（全部）
        String catelogId = (String) params.get("catelogId");
        if (!StringUtils.isEmpty(catelogId) && !"0".equalsIgnoreCase(catelogId)) {
            queryWrapper.eq("catalog_id", catelogId);
        }

        // 品牌，排除 "0"（全部）
        String brandId = (String) params.get("brandId");
        if (!StringUtils.isEmpty(brandId) && !"0".equalsIgnoreCase(brandId)) {
            queryWrapper.eq("brand_id", brandId);
        }

        // 价格区间最小值：price >= min
        String min = (String) params.get("min");
        if (!StringUtils.isEmpty(min)) {
            queryWrapper.ge("price", min);
        }

        // 价格区间最大值：price <= max，仅当 max > 0 时拼条件（前端默认传 0）
        String max = (String) params.get("max");
        if (!StringUtils.isEmpty(max)) {
            try {
                BigDecimal bigDecimal = new BigDecimal(max);
                if (bigDecimal.compareTo(BigDecimal.ZERO) > 0) {
                    queryWrapper.le("price", max);
                }
            } catch (NumberFormatException e) {
                // max 非数字时忽略该条件
            }
        }

        IPage<SkuInfoEntity> page = this.page(
                new Query<SkuInfoEntity>().getPage(params),
                queryWrapper
        );

        return new PageUtils(page);
    }

    @Override
    public void saveSkuInfo(SkuInfoEntity skuInfoEntity) {
        this.baseMapper.insert(skuInfoEntity);
    }

    @Override
    public List<SkuInfoEntity> getSkusBySpuId(Long spuId) {
        return this.baseMapper.selectList(
                new QueryWrapper<SkuInfoEntity>().eq("spu_id", spuId));
    }

    @Override
    public List<SkuInfoEntity> getSkuInfoListByIds(List<Long> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return Collections.emptyList();
        }
        return this.list(new QueryWrapper<SkuInfoEntity>().in("sku_id", skuIds));
    }

    /**
     * 查询 sku 详情页所需的全部数据（CompletableFuture 异步编排 + 异常降级）。
     * 核心数据（sku 基本信息）失败快速失败；非核心数据失败降级为空值，不影响详情页展示。
     */
    @Override
    public SkuItemVo item(Long skuId) {
        SkuItemVo skuItemVo = new SkuItemVo();

        // 1、sku 基本信息 pms_sku_info（核心）：失败不降级，下面判断后抛业务异常
        CompletableFuture<SkuInfoEntity> infoFuture = CompletableFuture.supplyAsync(
                () -> getById(skuId), threadPoolExecutor);

        // 2、sku 图片信息 pms_sku_images（非核心，独立查询）
        CompletableFuture<List<SkuImagesEntity>> imageFuture = CompletableFuture
                .supplyAsync(() -> skuImagesService.getImagesBySkuId(skuId), threadPoolExecutor)
                .exceptionally(ex -> {
                    logDegrade("图片", skuId, ex);
                    return Collections.emptyList();
                });

        // 3、spu 的销售属性组合（非核心，依赖基本信息）
        CompletableFuture<List<SkuItemSaleAttrVo>> saleAttrFuture = infoFuture
                .thenApplyAsync(res -> skuSaleAttrValueService.getSaleAttrsBySpuId(res.getSpuId()), threadPoolExecutor)
                .exceptionally(ex -> {
                    logDegrade("销售属性", skuId, ex);
                    return Collections.emptyList();
                });

        // 4、spu 介绍 pms_spu_info_desc（非核心，依赖基本信息）
        CompletableFuture<SpuInfoDescEntity> descFuture = infoFuture
                .thenApplyAsync(res -> spuInfoDescService.getById(res.getSpuId()), threadPoolExecutor)
                .exceptionally(ex -> {
                    logDegrade("spu 介绍", skuId, ex);
                    return null;
                });

        // 5、spu 规格参数（非核心，依赖基本信息）
        CompletableFuture<List<SpuItemAttrGroupVo>> baseAttrFuture = infoFuture
                .thenApplyAsync(res ->
                        attrGroupService.getAttrGroupWithAttrsBySpuId(res.getSpuId(), res.getCatalogId()),
                        threadPoolExecutor)
                .exceptionally(ex -> {
                    logDegrade("规格参数", skuId, ex);
                    return Collections.emptyList();
                });

        // 带超时等待：非核心任务的异常已在各自链上降级，这里只会因核心任务失败或超时而异常完成
        try {
            CompletableFuture.allOf(infoFuture, imageFuture, saleAttrFuture, descFuture, baseAttrFuture)
                    .get(ITEM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            log.error("商品详情查询超时，skuId={}", skuId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("商品详情查询线程被中断，skuId={}", skuId, e);
        } catch (ExecutionException e) {
            log.error("商品详情核心数据查询失败，skuId={}", skuId, e);
        }

        // 核心数据未完成或失败则快速失败；已完成且非空的才继续组装
        if (!infoFuture.isDone() || infoFuture.isCompletedExceptionally()) {
            throw new RRException("商品信息查询失败");
        }
        SkuInfoEntity info = infoFuture.join();
        if (info == null) {
            throw new RRException("商品不存在");
        }

        // 主线程统一组装：每个 future 已降级，getNow 对未完成的任务返回默认值且不阻塞
        skuItemVo.setInfo(info);
        skuItemVo.setImages(imageFuture.getNow(Collections.emptyList()));
        skuItemVo.setSaleAttr(saleAttrFuture.getNow(Collections.emptyList()));
        skuItemVo.setDesc(descFuture.getNow(null));
        skuItemVo.setGroupAttrs(baseAttrFuture.getNow(Collections.emptyList()));

        return skuItemVo;
    }

    /**
     * 记录降级日志；exceptionally 收到的常是 CompletionException，取根因便于排查。
     */
    private void logDegrade(String field, Long skuId, Throwable ex) {
        Throwable cause = ex instanceof CompletionException && ex.getCause() != null ? ex.getCause() : ex;
        log.warn("商品详情{}查询失败，降级为空值，skuId={}", field, skuId, cause);
    }

}