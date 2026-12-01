package com.flashpay.orderapi.order.service;

import org.springframework.stereotype.Service;

import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderResponse;

@Service
public class OrderService {

    // TODO 5, 6번: 판매 상태 확인 -> 재고 차감(비관적 락) -> 주문 저장
    // TODO 4번: 같은 idempotencyKey로 만든 주문이 있으면 그대로 반환
    public OrderResponse createOrder(String idempotencyKey, OrderCreateRequest request) {
        throw new UnsupportedOperationException("아직 구현 전");
    }
}
