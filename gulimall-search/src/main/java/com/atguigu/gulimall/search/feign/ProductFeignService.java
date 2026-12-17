package com.atguigu.gulimall.search.feign;

import com.atguigu.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * 远程调用商品服务：面包屑导航需要根据 attrId 查询属性名。
 */
@FeignClient("gulimall-product")
public interface ProductFeignService {

    /**
     * /product/attr/info/{attrId}
     * 返回 R 中 "attr" 字段为属性详情（含 attrName）。
     */
    @RequestMapping("/product/attr/info/{attrId}")
    R attrInfo(@PathVariable("attrId") Long attrId);
}
