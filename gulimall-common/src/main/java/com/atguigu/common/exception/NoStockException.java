package com.atguigu.common.exception;

/**
 * 商品库存不足异常
 */
public class NoStockException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private Long skuId;

    public NoStockException(Long skuId) {
        super("商品id：" + skuId + "库存不足");
        this.skuId = skuId;
    }

    public NoStockException(String message) {
        super(message);
    }

    public Long getSkuId() {
        return skuId;
    }

    public void setSkuId(Long skuId) {
        this.skuId = skuId;
    }

}
