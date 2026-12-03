package com.flashpay.orderapi.product.stock;

// DB 재고를 복구할 때 캐시(Redis) 재고도 같이 돌려놓기 위한 인터페이스
// 비관적 락 방식은 캐시가 없으니 아무것도 안 한다
public interface StockCache {

    void restore(Long productId, int quantity);
}
