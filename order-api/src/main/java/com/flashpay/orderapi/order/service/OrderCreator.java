package com.flashpay.orderapi.order.service;

import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderResponse;

// 재고 차감 방식별 구현체: PessimisticLockOrderCreator, RedisStockOrderCreator
// 어떤 걸 쓸지는 flashpay.stock.strategy 설정으로 고른다
public interface OrderCreator {

    OrderResponse create(String idempotencyKey, OrderCreateRequest request);
}
