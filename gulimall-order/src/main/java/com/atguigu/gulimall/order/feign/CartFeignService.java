package com.atguigu.gulimall.order.feign;

import com.atguigu.gulimall.order.vo.OrderItemVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * 远程调用购物车服务，获取订单确认页所需的已勾选购物项
 */
@FeignClient("gulimall-cart")
public interface CartFeignService {

    /**
     * 获取当前登录用户购物车中已勾选的购物项
     */
    @GetMapping("/currentUserCartItems")
    List<OrderItemVo> getCurrentUserCartItems();

}
