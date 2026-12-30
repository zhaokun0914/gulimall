package com.atguigu.gulimall.ware.service.impl;

import com.atguigu.common.exception.NoStockException;
import com.atguigu.common.to.SkuHasStockVo;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;
import com.atguigu.common.utils.R;
import com.atguigu.gulimall.ware.dao.WareSkuDao;
import com.atguigu.gulimall.ware.entity.WareSkuEntity;
import com.atguigu.gulimall.ware.feign.ProductFeignService;
import com.atguigu.gulimall.ware.service.WareSkuService;
import com.atguigu.gulimall.ware.vo.OrderItemVo;
import com.atguigu.gulimall.ware.vo.WareSkuLockVo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Slf4j
@Service("wareSkuService")
public class WareSkuServiceImpl extends ServiceImpl<WareSkuDao, WareSkuEntity> implements WareSkuService {

    @Autowired
    private WareSkuDao wareSkuDao;

    @Autowired
    private ProductFeignService productFeignService;

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        /**
         * skuId: 1
         * wareId: 1
         */
        QueryWrapper<WareSkuEntity> queryWrapper = new QueryWrapper<>();
        String skuId = (String) params.get("skuId");
        if (!StringUtils.isEmpty(skuId)) {
            queryWrapper.eq("sku_id", skuId);
        }
        String wareId = (String) params.get("wareId");
        if (!StringUtils.isEmpty(wareId)) {
            queryWrapper.eq("ware_id", wareId);
        }
        IPage<WareSkuEntity> page = this.page(
                new Query<WareSkuEntity>().getPage(params),
                queryWrapper
        );

        return new PageUtils(page);
    }

    @Override
    public void addStock(Long skuId, Long wareId, Integer skuNum) {
        // 没有库存记录则新增，有则增加库存
        List<WareSkuEntity> entities = wareSkuDao.selectList(
                new QueryWrapper<WareSkuEntity>().eq("sku_id", skuId).eq("ware_id", wareId));
        if (entities == null || entities.size() == 0) {
            WareSkuEntity skuEntity = new WareSkuEntity();
            skuEntity.setSkuId(skuId);
            skuEntity.setWareId(wareId);
            skuEntity.setStock(skuNum);
            skuEntity.setStockLocked(0);

            // 远程查询 sku 名称，调用失败不影响入库
            try {
                R info = productFeignService.info(skuId);
                if (info.getCode() == 0) {
                    Map<String, Object> data = (Map<String, Object>) info.get("skuInfo");
                    skuEntity.setSkuName((String) data.get("skuName"));
                }
            } catch (Exception e) {
                // 忽略远程调用异常
            }

            wareSkuDao.insert(skuEntity);
        } else {
            wareSkuDao.addStock(skuId, wareId, skuNum);
        }
    }

    @Override
    public List<SkuHasStockVo> getSkuHasStock(List<Long> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return Collections.emptyList();
        }
        // 一次批量查询所有 sku 的聚合库存，避免循环查询数据库
        List<SkuHasStockVo> stockList = baseMapper.getSkuHasStock(skuIds);
        Map<Long, Boolean> stockMap = stockList.stream()
                .collect(Collectors.toMap(SkuHasStockVo::getSkuId, SkuHasStockVo::getHasStock, (a, b) -> a));
        return skuIds.stream().map(skuId -> {
            SkuHasStockVo vo = new SkuHasStockVo();
            vo.setSkuId(skuId);
            // 没有库存记录的 sku 视为无货
            vo.setHasStock(Boolean.TRUE.equals(stockMap.get(skuId)));
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * 锁定订单库存：按 sku 依次尝试其有库存的仓库扣减可用库存（增加锁定库存），
     * 任一商品锁定失败则抛异常回滚本次已锁定的库存。
     *
     * @return
     */
    @Transactional(rollbackFor = NoStockException.class)
    @Override
    public Boolean orderLockStock(WareSkuLockVo vo) {
        List<OrderItemVo> locks = vo.getLocks();
        if (locks == null || locks.isEmpty()) {
            return false;
        }

        // 1、查出每个商品在哪些仓库有库存
        List<SkuWareHasStock> skuWareHasStocks = locks.stream().map(item -> {
            SkuWareHasStock hasStock = new SkuWareHasStock();
            hasStock.setSkuId(item.getSkuId());
            hasStock.setNum(item.getCount());
            hasStock.setWareIds(wareSkuDao.listWareIdHasSkuStock(item.getSkuId()));
            return hasStock;
        }).collect(Collectors.toList());

        // 2、锁定库存
        for (SkuWareHasStock hasStock : skuWareHasStocks) {
            boolean lockSuccess = false;
            List<Long> wareIds = hasStock.getWareIds();
            if (wareIds == null || wareIds.isEmpty()) {
                throw new NoStockException(hasStock.getSkuId());
            } else {
                for (Long wareId : wareIds) {
                    // 锁定成功返回 1
                    int rows = wareSkuDao.lockSkuStock(hasStock.getSkuId(), wareId, hasStock.getNum());
                    if (rows == 1) {
                        lockSuccess = true;
                        break;
                    }
                    // 当前仓库锁定失败，继续尝试下一个仓库
                }
            }
            if (!lockSuccess) {
                log.error("锁定库存失败，订单号={}，skuId={}，数量={}",
                        vo.getOrderSn(), hasStock.getSkuId(), hasStock.getNum());
                // 事务回滚，撤销本次订单已经锁定的库存
                throw new NoStockException(hasStock.getSkuId());
            }
        }
        return true;
    }

    /**
     * 某个 sku 的锁定任务：skuId、数量与有库存的仓库列表
     */
    @Data
    public static class SkuWareHasStock {
        private Long skuId;
        private Integer num;
        private List<Long> wareIds;
    }

}
