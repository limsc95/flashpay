package com.flashpay.orderapi.product.cache;

import java.time.LocalDateTime;

import com.flashpay.orderapi.product.domain.Product;

// 주문할 때 필요한, 잘 안 바뀌는 상품 정보만 담는다
// 재고는 계속 바뀌니까 넣지 않는다 (재고는 Redis가 담당)
public record ProductSnapshot(Long id, long price, LocalDateTime saleStartAt) {

    public static ProductSnapshot from(Product product) {
        return new ProductSnapshot(product.getId(), product.getPrice(), product.getSaleStartAt());
    }

    public boolean isSaleStarted(LocalDateTime now) {
        return !now.isBefore(saleStartAt);
    }
}
