package com.atguigu.gulimall.order.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 订单确认页模型：汇总收货地址、购物项、积分与库存等信息。
 */
@Data
public class OrderConfirmVo {

    /**
     * 会员收货地址列表
     */
    private List<MemberAddressVo> memberAddressVos;

    /**
     * 所有选中的购物项
     */
    private List<OrderItemVo> items;

    /**
     * 优惠券（会员积分）
     */
    private Integer integration;

    /**
     * 防止重复提交的令牌
     */
    private String orderToken;

    /**
     * 各 sku 是否有货，key 为 skuId
     */
    private Map<Long, Boolean> stocks;

    /**
     * 商品总件数
     */
    public Integer getCount() {
        Integer count = 0;
        if (items != null && items.size() > 0) {
            for (OrderItemVo item : items) {
                count += item.getCount();
            }
        }
        return count;
    }

    /**
     * 订单总额 = 所有购物项单价 * 数量之和
     */
    public BigDecimal getTotal() {
        BigDecimal total = BigDecimal.ZERO;
        if (items != null && items.size() > 0) {
            for (OrderItemVo item : items) {
                BigDecimal itemPrice = item.getPrice().multiply(new BigDecimal(item.getCount().toString()));
                total = total.add(itemPrice);
            }
        }
        return total;
    }

    /**
     * 应付价格，暂等于订单总额
     */
    public BigDecimal getPayPrice() {
        return getTotal();
    }

}
