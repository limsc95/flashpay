package com.flashpay.orderapi.payment.gateway;

import java.time.LocalDateTime;

// PG 승인 결과는 세 가지 중 하나
// Unknown: 타임아웃이나 PG 서버 오류처럼 승인이 됐는지 안 됐는지 모르는 경우 -> 실패로 처리하면 안 된다
public sealed interface PaymentGatewayResult {

    record Approved(String method, LocalDateTime approvedAt) implements PaymentGatewayResult {
    }

    record Failed(String code, String message) implements PaymentGatewayResult {
    }

    record Unknown(String reason) implements PaymentGatewayResult {
    }
}
