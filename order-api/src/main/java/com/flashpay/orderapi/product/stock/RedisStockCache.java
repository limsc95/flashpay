package com.flashpay.orderapi.product.stock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.flashpay.orderapi.product.repository.RedisStockRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "flashpay.stock.strategy", havingValue = "redis")
public class RedisStockCache implements StockCache {

    private final RedisStockRepository redisStockRepository;

    @Override
    public void restore(Long productId, int quantity) {
        redisStockRepository.increase(productId, quantity);
    }
}
