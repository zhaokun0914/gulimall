package com.atguigu.gulimall.order.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.vo.OrderConfirmVo;
import com.atguigu.gulimall.order.vo.OrderSubmitVo;
import com.atguigu.gulimall.order.vo.SubmitOrderResponseVo;

import java.util.Map;

/**
 * 订单
 *
 * @author Kavin
 * @email Kavin@gmail.com
 * @date 2026-06-09 20:57:46
 */
public interface OrderService extends IService<OrderEntity> {

    PageUtils queryPage(Map<String, Object> params);

    /**
     * 获取订单确认页所需的数据
     */
    OrderConfirmVo confirmOrder();

    /**
     * 提交订单
     */
    SubmitOrderResponseVo submitOrder(OrderSubmitVo vo);

    /**
     * 本地事务传播行为示例：a 方法开启事务后通过代理对象调用本类的 b、c 方法
     */
    void a();

    /**
     * 本地事务传播行为示例：REQUIRED 加入当前事务（timeout 会被 a 的事务设置覆盖）
     */
    void b();

    /**
     * 本地事务传播行为示例：REQUIRES_NEW 挂起当前事务并创建新事务
     */
    void c();
}

