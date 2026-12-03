package com.flashpay.orderapi.payment.gateway.toss;

import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

// HTTP Service Client: 인터페이스만 선언하면 Spring이 구현체를 만들어준다
@HttpExchange("/v1/payments")
public interface TossPaymentsApi {

    @PostExchange("/confirm")
    TossPaymentResponse confirm(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody TossConfirmRequest request
    );
}
