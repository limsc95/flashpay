package com.flashpay.orderapi.order.dto;

import java.time.LocalDateTime;

import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.domain.OrderStatus;

public record OrderResponse(
        Long orderId,
        Long productId,
        int quantity,
        long amount,
        OrderStatus status,
        LocalDateTime createdAt
) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getProductId(),
                order.getQuantity(),
                order.getAmount(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
