package com.hmdp.config;

import com.hmdp.entity.VoucherOrder;
import com.hmdp.service.impl.VoucherOrderServiceImpl;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.*;
import org.springframework.stereotype.Component;

/**
 * ClassName:
 * Description: TODO
 * Datetime: 2026/5/31 12:55
 * Author: novice21
 * Version: 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SpringRabbitListener {
    public static final String DLX_EXCHANGE_NAME = "dlx_exchange"; // 死信交换机
    public static final String DLX_ROUTING_KEY = "dlx"; // 死信路由键
    public static final String NORMAL_EXCHANGE_NAME = "seckill.direct"; // 秒杀交换机
    public static final String NORMAL_QUEUE_NAME = "direct.queue1"; // 秒杀队列

    private final VoucherOrderServiceImpl voucherOrderService;

    /**
     * 监听direct.queue1消息队列，如果不存在
     * 就创建相关交换机，队列和绑定关系，然后进行消费
     * 配置文件里开启了prefetch = 5 线程会抢占式获取消息队列信息
     *
     * @param voucherOrder 优惠券订单信息
     */
    @RabbitListener(bindings = @QueueBinding(
            exchange = @Exchange(name = NORMAL_EXCHANGE_NAME, type = ExchangeTypes.DIRECT),//设置交换机名称和类型，默认为DIRECT类型与自动持久化
            key = {"seckill.order"}, //设定RoutingKey
            value = @Queue(name = NORMAL_QUEUE_NAME, durable = "true", arguments = {
                    @Argument(name = "x-queue-mode", value = "lazy"), // 开启lazy队列模式，消息直接存入磁盘
                    @Argument(name = "x-dead-letter-exchange", value = DLX_EXCHANGE_NAME), // 绑定死信交换机
                    @Argument(name = "x-dead-letter-routing-key", value = DLX_ROUTING_KEY) // 绑定死信路由键
            })
    ),
            concurrency = "1-10" // 启动动态线程池（最低1个，最多10个）并发消费
    )
    public void receiveMessage(VoucherOrder voucherOrder, Message message, Channel channel) throws Exception {
        log.info("接收到的消息 ID:{}，订单ID: {}，用户ID: {}，优惠券ID: {}",
                message.getMessageProperties().getMessageId(),
                voucherOrder.getId(),
                voucherOrder.getUserId(),
                voucherOrder.getVoucherId());
        try {
            voucherOrderService.handleVoucherOrder(voucherOrder);
            log.info("订单处理成功: 订单ID {}", voucherOrder.getId());
        } catch (Exception e) {
            log.error("订单处理失败: 订单ID {}, 错误: {}", voucherOrder.getId(), e.getMessage(), e);
            throw e; // 抛出异常触发重试机制（application.yaml 中配置了最多重试3次）
        }
    }
}
