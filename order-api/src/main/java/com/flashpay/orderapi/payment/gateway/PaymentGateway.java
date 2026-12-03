package com.flashpay.orderapi.payment.gateway;

// PG사 연동 인터페이스. 지금은 토스페이먼츠 구현만 있고, 테스트에서는 Mock으로 바꿔 끼운다
public interface PaymentGateway {

    PaymentGatewayResult confirm(String paymentKey, String paymentOrderId, long amount);
}
