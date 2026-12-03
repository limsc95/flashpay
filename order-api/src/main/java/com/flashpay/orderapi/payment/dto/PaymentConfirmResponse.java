package com.flashpay.orderapi.payment.dto;

import java.time.LocalDateTime;

import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.domain.OrderStatus;
import com.flashpay.orderapi.payment.domain.Payment;
import com.flashpay.orderapi.payment.domain.PaymentStatus;

public record PaymentConfirmResponse(
        Long orderId,
        String paymentOrderId,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        long amount,
        String method,
        LocalDateTime approvedAt
) {

    public static PaymentConfirmResponse of(Order order, Payment payment) {
        return new PaymentConfirmResponse(
                order.getId(),
                order.getPaymentOrderId(),
                order.getStatus(),
                payment.getStatus(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getApprovedAt()
        );
    }
}
