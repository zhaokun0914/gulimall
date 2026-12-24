package com.atguigu.gulimall.cart.vo;

import java.math.BigDecimal;
import java.util.List;

/**
 * 整个购物车，由多个购物项组成
 * 需要计算的属性必须重写 getter，保证每次获取时都重新计算
 */
public class CartVo {

    /**
     * 购物车子项信息
     */
    private List<CartItemVo> items;

    /**
     * 商品总数量
     */
    private Integer countNum;

    /**
     * 商品类型数量
     */
    private Integer countType;

    /**
     * 商品总价
     */
    private BigDecimal totalAmount;

    /**
     * 减免价格
     */
    private BigDecimal reduce = new BigDecimal("0.00");

    public List<CartItemVo> getItems() {
        return items;
    }

    public void setItems(List<CartItemVo> items) {
        this.items = items;
    }

    /**
     * 商品总数量 = 所有购物项数量之和
     */
    public Integer getCountNum() {
        int count = 0;
        if (items != null && items.size() > 0) {
            for (CartItemVo item : items) {
                if (item.getCount() != null) {
                    count += item.getCount();
                }
            }
        }
        return count;
    }

    /**
     * 商品类型数量 = 购物项个数
     */
    public Integer getCountType() {
        int count = 0;
        if (items != null && items.size() > 0) {
            for (CartItemVo item : items) {
                count += 1;
            }
        }
        return count;
    }

    /**
     * 商品总价 = 勾选购物项的总价之和 - 减免价格
     */
    public BigDecimal getTotalAmount() {
        BigDecimal amount = BigDecimal.ZERO;
        if (items != null && items.size() > 0) {
            for (CartItemVo item : items) {
                if (Boolean.TRUE.equals(item.getCheck())) {
                    amount = amount.add(item.getTotalPrice());
                }
            }
        }
        return amount.subtract(getReduce());
    }

    public BigDecimal getReduce() {
        return reduce;
    }

    public void setReduce(BigDecimal reduce) {
        this.reduce = reduce;
    }

}
