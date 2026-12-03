package com.flashpay.orderapi.product.stock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "flashpay.stock.strategy", havingValue = "pessimistic", matchIfMissing = true)
public class NoopStockCache implements StockCache {

    @Override
    public void restore(Long productId, int quantity) {
        // 비관적 락 방식은 DB 재고만 있다
    }
}
