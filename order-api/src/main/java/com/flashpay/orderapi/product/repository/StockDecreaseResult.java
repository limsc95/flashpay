package com.flashpay.orderapi.product.repository;

public enum StockDecreaseResult {
    DECREASED,       // 차감 성공
    SOLD_OUT,        // 재고 부족
    NOT_INITIALIZED  // Redis에 재고 키가 없음
}
