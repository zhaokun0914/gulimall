package com.atguigu.gulimall.order.feign;

import com.atguigu.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 远程调用商品服务，获取构造订单项所需的 SPU 信息
 */
@FeignClient("gulimall-product")
public interface ProductFeignService {

    /**
     * 根据 skuId 查询所属的 SPU 信息
     */
    @RequestMapping("/product/spuinfo/skuId/{skuId}")
    R getSpuBySkuId(@PathVariable("skuId") Long skuId);

    /**
     * 根据 skuId 查询 SKU 信息
     */
    @RequestMapping("/product/skuinfo/info/{skuId}")
    R info(@PathVariable("skuId") Long skuId);

}
