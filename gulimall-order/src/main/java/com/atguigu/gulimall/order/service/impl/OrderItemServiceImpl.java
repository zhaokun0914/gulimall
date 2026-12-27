package com.atguigu.gulimall.order.service.impl;

import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitHandler;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.util.Map;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.atguigu.common.utils.PageUtils;
import com.atguigu.common.utils.Query;

import com.atguigu.gulimall.order.dao.OrderItemDao;
import com.atguigu.gulimall.order.entity.OrderEntity;
import com.atguigu.gulimall.order.entity.OrderItemEntity;
import com.atguigu.gulimall.order.entity.OrderReturnReasonEntity;
import com.atguigu.gulimall.order.service.OrderItemService;

/**
 * 订单项服务实现
 * @RabbitListener 标注在类上表示监听哪些队列
 * @RabbitHandler 标注在方法上，按消息类型重载区分不同的消息
 */
@Slf4j
@Service("orderItemService")
@RabbitListener(queues = {"hello-java-queue"})
public class OrderItemServiceImpl extends ServiceImpl<OrderItemDao, OrderItemEntity> implements OrderItemService {

    @Override
    public PageUtils queryPage(Map<String, Object> params) {
        IPage<OrderItemEntity> page = this.page(
                new Query<OrderItemEntity>().getPage(params),
                new QueryWrapper<OrderItemEntity>()
        );

        return new PageUtils(page);
    }

    /**
     * 接收原始消息：可以获取消息体与消息头
     */
    @RabbitHandler
    public void receiveMessage(Message message, Channel channel) throws IOException {
        byte[] body = message.getBody();
        MessageProperties messageProperties = message.getMessageProperties();
        log.info("接收到原始消息，消息体：{}，消息头：{}", new String(body), messageProperties);
        // 手动确认消息
        long deliveryTag = messageProperties.getDeliveryTag();
        // deliveryTag：消息的唯一标识；multiple：是否批量确认
        channel.basicAck(deliveryTag, false);
        // 拒绝消息：requeue 为 false 表示不重新入队，直接丢弃（或进入死信队列）
        // channel.basicNack(deliveryTag, false, false);
    }

    /**
     * 接收退货原因实体消息
     */
    @RabbitHandler
    public void receiveMessage(OrderReturnReasonEntity content, Channel channel, Message message) throws IOException {
        log.info("接收到退货原因消息：{}", content);
        channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
    }

    /**
     * 接收订单实体消息
     */
    @RabbitHandler
    public void receiveMessage(OrderEntity content, Channel channel, Message message) throws IOException {
        log.info("接收到订单消息：{}", content);
        channel.basicAck(message.getMessageProperties().getDeliveryTag(), false);
    }

}
