package com.atguigu.gulimall.order.web;

import com.atguigu.gulimall.order.entity.OrderEntity;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Date;
import java.util.UUID;

/**
 * 延时队列定时关单测试控制器
 */
@Controller
public class HelloController {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * 模拟订单创建成功：发送订单创建消息到订单事件交换机，
     * 消息会先进入延时队列，1 分钟后被路由到订单释放队列触发关单监听
     */
    @ResponseBody
    @GetMapping("/test/createOrder")
    public String createOrderTest() {
        // 模拟订单下单成功
        OrderEntity orderEntity = new OrderEntity();
        orderEntity.setOrderSn(UUID.randomUUID().toString());
        orderEntity.setModifyTime(new Date());
        // 给 MQ 发送消息：订单创建成功，使用 order.create.order 路由键进入延时队列
        rabbitTemplate.convertAndSend("order-event-exchange", "order.create.order", orderEntity);
        return "ok";
    }
}
