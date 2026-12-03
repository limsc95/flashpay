package com.flashpay.orderapi.order.dto;

import java.time.LocalDateTime;

import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.domain.OrderStatus;

public record OrderResponse(
        Long orderId,
        String paymentOrderId,   // 결제위젯 requestPayment()의 orderId로 넘기는 값
        Long productId,
        int quantity,
        long amount,
        OrderStatus status,
        LocalDateTime createdAt
) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getPaymentOrderId(),
                order.getProductId(),
                order.getQuantity(),
                order.getAmount(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
