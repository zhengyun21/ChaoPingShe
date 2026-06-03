-- 1.参数列表
-- 1.1.优惠券id
local voucherId = ARGV[1]
-- 1.2.用户id
local userId = ARGV[2]
---- 1.3.订单id
--local orderId = ARGV[3]

-- 2.数据key
-- 2.1.库存key
local stockKey = 'seckill:stock:' .. voucherId
-- 2.2.订单key
local orderKey = 'seckill:order:' .. voucherId

-- 3.脚本业务
-- 3.1.判断库存是否充足 get stockKey
if(tonumber(redis.call('get', stockKey)) <= 0) then
    -- 3.2.库存不足，返回 1
    return 1
end
-- 3.2.判断用户是否下单 SISMEMBER orderKey userId
if(redis.call('sismember', orderKey, userId) == 1) then
    -- 3.3.存在，说明是重复下单，返回 2
    return 2
end
-- 3.4.扣库存 incrby stockKey -1
redis.call('incrby', stockKey, -1)
-- 3.5.下单（保存用户）sadd orderKey userId
redis.call('sadd', orderKey, userId)
return 0
public class CorrelationData {
    private final String id;                                    // 消息唯一标识
    private final CompletableFuture<Confirm> future;             // ↓ 异步结果的"占位符"
    //                                       ┌────────────────────────────┐
    //                                       │  CompletableFuture          │
    //                                       │  初始：空（尚未完成）         │
    //                                       │                            │
    //                                       │  get() 调用会阻塞等待         │
    //                                       │  直到另一个线程调用           │
    //                                       │  future.complete(confirm)   │
    //                                       └────────────────────────────┘
}public class CorrelationData {
    private final String id;                                    // 消息唯一标识
    private final CompletableFuture<Confirm> future;             // ↓ 异步结果的"占位符"
    //                                       ┌────────────────────────────┐
    //                                       │  CompletableFuture          │
    //                                       │  初始：空（尚未完成）         │
    //                                       │                            │
    //                                       │  get() 调用会阻塞等待         │
    //                                       │  直到另一个线程调用           │
    //                                       │  future.complete(confirm)   │
    //                                       └────────────────────────────┘
}
---- 3.6.发送消息到队列中， XADD stream.orders * k1 v1 k2 v2 ...
--redis.call('xadd', 'stream.orders', '*', 'userId', userId, 'voucherId', voucherId, 'id', orderId)
