package com.atguigu.gulimall.order.feign;

import com.atguigu.common.utils.R;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 远程调用会员服务，获取订单确认页所需的会员收货地址
 */
@FeignClient("gulimall-member")
public interface MemberFeignService {

    /**
     * 查询指定会员的全部收货地址
     */
    @GetMapping("/member/memberreceiveaddress/{memberId}/addresses")
    R getAddress(@PathVariable("memberId") Long memberId);

}
