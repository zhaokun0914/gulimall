package com.atguigu.gulimall.cart.feign;

import com.atguigu.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 远程调用商品服务，获取添加购物车所需的 sku 信息
 */
@FeignClient("gulimall-product")
public interface ProductFeignService {

    /**
     * 查询 sku 基本信息
     */
    @GetMapping("/product/skuinfo/info/{skuId}")
    R getInfo(@PathVariable("skuId") Long skuId);

    /**
     * 查询 sku 销售属性组合列表
     */
    @GetMapping("/product/skusaleattrvalue/stringlist/{skuId}")
    List<String> getSkuSaleAttrValues(@PathVariable("skuId") Long skuId);

    /**
     * 根据 skuId 集合批量查询 sku 信息
     */
    @PostMapping("/product/skuinfo/batchInfo")
    R getBatchInfo(@RequestBody List<Long> skuIds);

}
