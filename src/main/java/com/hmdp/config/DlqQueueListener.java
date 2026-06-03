package com.hmdp.config;

import com.hmdp.entity.VoucherOrder;
import com.hmdp.service.impl.VoucherOrderServiceImpl;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DlqQueueListener {

    private final VoucherOrderServiceImpl voucherOrderService;

    @RabbitListener(queues = DeadLetterConfig.DLQ_QUEUE_NAME)
    public void handleDlqMessage(VoucherOrder voucherOrder, Message message, Channel channel) {
        log.warn("收到死信消息: orderId={}, voucherId={}, userId={}",
                voucherOrder.getId(), voucherOrder.getVoucherId(), voucherOrder.getUserId());
        voucherOrderService.handleDlqOrder(voucherOrder);
    }
}
