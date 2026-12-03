package com.flashpay.orderapi.payment.gateway.toss;

import java.time.OffsetDateTime;

// 토스 Payment 객체 중 필요한 필드만 받는다
public record TossPaymentResponse(
        String paymentKey,
        String orderId,
        String status,
        String method,
        long totalAmount,
        OffsetDateTime approvedAt
) {
}
