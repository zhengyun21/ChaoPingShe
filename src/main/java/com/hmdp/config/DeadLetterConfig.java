package com.hmdp.config;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ClassName:
 * Description: TODO
 * Datetime: 2026/5/31 14:46
 * Author: novice21
 * Version: 1.0
 */
@Configuration
public class DeadLetterConfig {
    // 死信相关常量（参考文档命名规范）
    public static final String DLX_EXCHANGE_NAME = "dlx_exchange"; // 死信交换机
    public static final String DLQ_QUEUE_NAME = "dlx_queue"; // 死信队列
    public static final String DLX_ROUTING_KEY = "dlx"; // 死信路由键
    // 原队列相关常量（产生死信的队列）

    // 1. 声明死信交换机（Topic类型，支持多路由规则）
    @Bean("dlxExchange")
    public Exchange dlxExchange() {
        return ExchangeBuilder.topicExchange(DLX_EXCHANGE_NAME)
                .durable(true) // 持久化：服务重启后交换机不丢失
                .build();
    }

    // 2. 声明死信队列（存储死信，需持久化避免重启丢失）
    @Bean("dlqQueue")
    public org.springframework.amqp.core.Queue dlqQueue() {
        return QueueBuilder.durable(DLQ_QUEUE_NAME)
                .build();
    }

    // 3. 绑定：死信交换机与死信队列（路由键为"dlx"）
    @Bean("dlxBinding")
    public Binding dlxBinding(
            @Qualifier("dlxExchange") Exchange dlxExchange,
            @Qualifier("dlqQueue") Queue dlqQueue) {
        return BindingBuilder.bind(dlqQueue)
                .to(dlxExchange)
                .with(DLX_ROUTING_KEY)
                .noargs();
    }
}
