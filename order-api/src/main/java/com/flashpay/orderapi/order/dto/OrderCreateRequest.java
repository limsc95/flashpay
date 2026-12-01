package com.flashpay.orderapi.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

// memberId는 인증을 붙이면 토큰에서 꺼내도록 바꿀 예정
public record OrderCreateRequest(
        @NotNull(message = "필수 값입니다.")
        Long memberId,

        @NotNull(message = "필수 값입니다.")
        Long productId,

        @NotNull(message = "필수 값입니다.")
        @Positive(message = "1 이상이어야 합니다.")
        @Max(value = 10, message = "한 번에 10개까지 주문할 수 있습니다.")
        Integer quantity
) {
}
