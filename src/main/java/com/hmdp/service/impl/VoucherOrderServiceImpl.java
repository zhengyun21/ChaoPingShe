package com.hmdp.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.hmdp.service.IVoucherOrderService;
import com.hmdp.utils.RedisIdWorker;
import com.hmdp.utils.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
    @Resource
    private RabbitTemplate rabbitTemplate;
    @Resource
    private ISeckillVoucherService seckillVoucherService;
    @Resource
    private RedisIdWorker redisIdWorker;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private RedissonClient redissonClient;

    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
    private static final DefaultRedisScript<Long> SECKILL_ROLLBACK_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);

        SECKILL_ROLLBACK_SCRIPT = new DefaultRedisScript<>();
        SECKILL_ROLLBACK_SCRIPT.setLocation(new ClassPathResource("seckill_rollback.lua"));
        SECKILL_ROLLBACK_SCRIPT.setResultType(Long.class);
    }

    @Override
    public Result seckillVoucher(Long voucherId) {
        // 1.执行lua脚本
        Long result = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(),
                UserHolder.getUser().getId().toString()
        );
        int r = result.intValue();
        // 2.判断结果是否为0
        if (r != 0) {
            // 2.1.不为0 ，代表没有购买资格
            return Result.fail(r == 1 ? "库存不足" : "不能重复下单");
        }
        long orderId = redisIdWorker.nextId("order");
        Long userId = UserHolder.getUser().getId();
        VoucherOrder voucherOrder = new VoucherOrder();
        voucherOrder.setUserId(userId);
        voucherOrder.setVoucherId(voucherId);
        voucherOrder.setId(orderId);

        // 发送消息给rabbitmq交换机
        CorrelationData correlationData = new CorrelationData(UUID.randomUUID().toString());
        rabbitTemplate.convertAndSend("seckill.direct", "seckill.order", voucherOrder, correlationData);

        try {
            CorrelationData.Confirm confirm = correlationData.getFuture().get(3, TimeUnit.SECONDS);
            if (!confirm.isAck()) {
                log.error("消息发送失败，执行Redis库存补偿: orderId={}", orderId);
                rollbackRedisStock(voucherId, userId);
                return Result.fail("系统繁忙，请稍后重试");
            }
        } catch (Exception e) {
            log.error("等待消息确认异常，执行Redis库存补偿: orderId={}", orderId, e);
            rollbackRedisStock(voucherId, userId);
            return Result.fail("系统繁忙，请稍后重试");
        }

        return Result.ok(orderId);
    }

    @Transactional
    public void handleVoucherOrder(VoucherOrder voucherOrder) throws InterruptedException {
        Long userId = voucherOrder.getUserId();
        // 幂等性检查：先检查订单是否已存在（防止重复消费）
        Long count = query()
                .eq("user_id", userId)
                .eq("voucher_id", voucherOrder.getVoucherId())
                .count();
        if (count > 0) {
            // 用户已经购买过了（幂等处理，直接ACK）
            log.warn("幂等拦截：用户 {} 已经购买过优惠券 {}，跳过重复订单", userId, voucherOrder.getVoucherId());
            return;
        }

        // 创建分布式锁（防止并发场景下同一用户重复创建订单）(兜底)
        RLock lock = redissonClient.getLock("lock:order:" + userId);
        // 获取锁
        boolean isLock = lock.tryLock(1, TimeUnit.SECONDS);
        // 判断是否获取锁成功
        if (!isLock) {
            // 获取锁失败，说明该用户正在处理订单（消息会重试消费）
            log.warn("用户 {} 正在处理订单，消息稍后重试", userId);
            throw new RuntimeException("用户订单处理中，请稍后重试");
        }
        try {
            // 二次检查：防止锁释放期间出现重复订单
            count = query()
                    .eq("user_id", userId)
                    .eq("voucher_id", voucherOrder.getVoucherId())
                    .count();
            if (count > 0) {
                log.warn("幂等拦截（锁后检查）：用户 {} 已经购买过优惠券 {}，跳过重复订单", userId, voucherOrder.getVoucherId());
                return;
            }

            // 扣减库存
            boolean success = seckillVoucherService
                    .update()
                    .setSql("stock = stock - 1") // set stock = stock - 1
                    .eq("voucher_id", voucherOrder.getVoucherId()).gt("stock", 0) // where id = ? and stock > 0
                    .update();
            if (!success) {
                // 扣减失败，库存不足（消息会进入死信队列）
                log.error("库存不足：优惠券 {} 库存已耗尽", voucherOrder.getVoucherId());
                throw new RuntimeException("库存不足");
            }
            // 创建订单
            save(voucherOrder);
            log.info("订单创建成功：用户 {} 购买优惠券 {}，订单ID: {}", userId, voucherOrder.getVoucherId(), voucherOrder.getId());
        } finally {
            // 释放锁（防止非当前线程持有锁时抛异常）
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public void handleDlqOrder(VoucherOrder voucherOrder) {
        Long voucherId = voucherOrder.getVoucherId();
        Long userId = voucherOrder.getUserId();

        Long count = query()
                .eq("user_id", userId)
                .eq("voucher_id", voucherId)
                .count();
        if (count > 0) {
            log.warn("死信消息但订单已存在（之前重试可能已成功），跳过补偿: orderId={}", voucherOrder.getId());
            return;
        }

        log.error("死信消息最终失败，执行Redis库存补偿: orderId={}, voucherId={}, userId={}",
                voucherOrder.getId(), voucherId, userId);
        rollbackRedisStock(voucherId, userId);
    }

    private void rollbackRedisStock(Long voucherId, Long userId) {
        stringRedisTemplate.execute(
                SECKILL_ROLLBACK_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(), userId.toString()
        );
    }
}
