package com.flashpay.orderapi.product.repository;

import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class RedisStockRepository {

    private static final String KEY_PREFIX = "stock:product:";

    // 키가 없으면 DB 재고로 초기화 -> 재고가 충분하면 차감하고 1, 부족하면 0
    // 확인과 차감을 스크립트 하나로 묶어서 Redis 안에서 한 번에(원자적으로) 실행된다
    private static final RedisScript<Long> DECREASE_SCRIPT = RedisScript.of("""
            if redis.call('EXISTS', KEYS[1]) == 0 then
                redis.call('SET', KEYS[1], ARGV[2])
            end
            local stock = tonumber(redis.call('GET', KEYS[1]))
            local quantity = tonumber(ARGV[1])
            if stock < quantity then
                return 0
            end
            redis.call('DECRBY', KEYS[1], quantity)
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    public boolean tryDecrease(Long productId, int quantity, int initialStock) {
        Long result = redisTemplate.execute(
                DECREASE_SCRIPT,
                List.of(key(productId)),
                String.valueOf(quantity),
                String.valueOf(initialStock)
        );
        return result != null && result == 1L;
    }

    public void increase(Long productId, int quantity) {
        redisTemplate.opsForValue().increment(key(productId), quantity);
    }

    public Integer get(Long productId) {
        String value = redisTemplate.opsForValue().get(key(productId));
        return value == null ? null : Integer.valueOf(value);
    }

    public void delete(Long productId) {
        redisTemplate.delete(key(productId));
    }

    private String key(Long productId) {
        return KEY_PREFIX + productId;
    }
}
