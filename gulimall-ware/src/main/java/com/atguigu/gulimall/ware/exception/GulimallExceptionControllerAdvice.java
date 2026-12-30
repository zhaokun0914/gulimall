package com.atguigu.gulimall.ware.exception;

import com.atguigu.common.exception.BizCodeEnume;
import com.atguigu.common.exception.NoStockException;
import com.atguigu.common.exception.RRException;
import com.atguigu.common.utils.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 库存服务统一异常处理。
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.atguigu.gulimall.ware.controller")
public class GulimallExceptionControllerAdvice {

    /**
     * 业务异常，按 RRException 中的业务错误码和消息返回
     */
    @ExceptionHandler(RRException.class)
    public R handleRRException(RRException e) {
        log.error("业务异常：{}", e.getMessage());
        return R.error(e.getCode(), e.getMsg());
    }

    /**
     * 商品库存不足异常
     */
    @ExceptionHandler(NoStockException.class)
    public R handleNoStockException(NoStockException e) {
        log.error("库存不足：{}", e.getMessage());
        return R.error(BizCodeEnume.NO_STOCK_EXCEPTION.getCode(),
                BizCodeEnume.NO_STOCK_EXCEPTION.getMsg());
    }
}
