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

    // 키 없음 -1, 재고 부족 0, 차감 성공 1
    // 확인과 차감을 스크립트 하나로 묶어서 Redis 안에서 한 번에(원자적으로) 실행된다
    private static final RedisScript<Long> DECREASE_SCRIPT = RedisScript.of("""
            local stock = redis.call('GET', KEYS[1])
            if not stock then
                return -1
            end
            local quantity = tonumber(ARGV[1])
            if tonumber(stock) < quantity then
                return 0
            end
            redis.call('DECRBY', KEYS[1], quantity)
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    public StockDecreaseResult tryDecrease(Long productId, int quantity) {
        Long result = redisTemplate.execute(DECREASE_SCRIPT, List.of(key(productId)), String.valueOf(quantity));
        if (result == null || result == -1L) {
            return StockDecreaseResult.NOT_INITIALIZED;
        }
        return result == 1L ? StockDecreaseResult.DECREASED : StockDecreaseResult.SOLD_OUT;
    }

    // 동시에 여러 요청이 초기화해도 처음 한 번만 들어간다 (SET NX)
    public void initIfAbsent(Long productId, int stock) {
        redisTemplate.opsForValue().setIfAbsent(key(productId), String.valueOf(stock));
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
