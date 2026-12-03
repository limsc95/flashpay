package com.flashpay.orderapi.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// 결제위젯 successUrl로 돌아온 쿼리 파라미터를 그대로 받는다
// orderId는 우리 주문 id가 아니라 paymentOrderId(UUID)
public record PaymentConfirmRequest(
        @NotBlank(message = "필수 값입니다.")
        String paymentKey,

        @NotBlank(message = "필수 값입니다.")
        String orderId,

        @NotNull(message = "필수 값입니다.")
        @Positive(message = "1 이상이어야 합니다.")
        Long amount
) {
}
