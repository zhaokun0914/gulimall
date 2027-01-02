package com.atguigu.gulimall.order.config;

import com.atguigu.gulimall.order.entity.OrderEntity;
import com.rabbitmq.client.Channel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.util.HashMap;

/**
 * RabbitMQ 延时队列配置（定时关单模拟）：
 * 订单创建成功后发送消息到 order-event-exchange，经 order.create.order 路由到
 * 死信队列 order.delay.queue，消息在队列中存活 1 分钟后成为死信，
 * 通过死信交换机重新路由到 order.release.order.queue，由消费者监听处理。
 */
@Slf4j
@Configuration
public class MyMQConfig {

    /**
     * 延时队列（死信队列）：
     * 1、x-dead-letter-exchange：消息过期成为死信后转发到的交换机
     * 2、x-dead-letter-routing-key：死信转发时使用的路由键
     * 3、x-message-ttl：消息在队列中的存活时间（毫秒），测试阶段设为 1 分钟
     * 注意：队列一旦在 RabbitMQ 中创建，后续修改属性声明不会覆盖，需要先删除原队列
     */
    @Bean
    public Queue orderDelayQueue() {
        /*
            Queue(String name,  队列名字
            boolean durable,  是否持久化
            boolean exclusive,  是否排他
            boolean autoDelete, 是否自动删除
            Map<String, Object> arguments) 属性
         */
        HashMap<String, Object> arguments = new HashMap<>();
        arguments.put("x-dead-letter-exchange", "order-event-exchange");
        arguments.put("x-dead-letter-routing-key", "order.release.order");
        arguments.put("x-message-ttl", 60000);
        return new Queue("order.delay.queue", true, false, false, arguments);
    }

    /**
     * 普通队列：监听订单释放消息（延迟 1 分钟后的订单创建消息会路由到这里）
     */
    @Bean
    public Queue orderReleaseOrderQueue() {
        return new Queue("order.release.order.queue", true, false, false);
    }

    /**
     * 订单事件交换机：使用 Topic 类型，按路由键匹配多个队列
     */
    @Bean
    public Exchange orderEventExchange() {
        /*
         *   String name,
         *   boolean durable,
         *   boolean autoDelete,
         *   Map<String, Object> arguments
         * */
        return new TopicExchange("order-event-exchange", true, false);
    }

    /**
     * 绑定：订单创建消息 -> 延时队列
     */
    @Bean
    public Binding orderCreateOrderBinding() {
        /*
         * String destination, 目的地（队列名或者交换机名字）
         * DestinationType destinationType, 目的地类型（Queue、Exchange）
         * String exchange,
         * String routingKey,
         * Map<String, Object> arguments
         * */
        return new Binding("order.delay.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.create.order",
                null);
    }

    /**
     * 绑定：订单释放消息 -> 订单释放队列
     */
    @Bean
    public Binding orderReleaseOrderBinding() {
        return new Binding("order.release.order.queue",
                Binding.DestinationType.QUEUE,
                "order-event-exchange",
                "order.release.order",
                null);
    }

    /**
     * 监听订单释放队列：能从这里收到的消息都是延迟 1 分钟后的消息，
     * 测试阶段只打印订单信息并手动确认消息。
     */
    @RabbitListener(queues = "order.release.order.queue")
    public void listen(OrderEntity order, Channel channel, Message message) throws IOException {
        log.info("收到过期的订单信息，准备关闭订单：{}", order.getOrderSn());
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        channel.basicAck(deliveryTag, false);
    }
}
