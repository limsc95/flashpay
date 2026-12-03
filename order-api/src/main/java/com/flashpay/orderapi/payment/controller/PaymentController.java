package com.flashpay.orderapi.payment.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flashpay.orderapi.payment.domain.PaymentStatus;
import com.flashpay.orderapi.payment.dto.PaymentConfirmRequest;
import com.flashpay.orderapi.payment.dto.PaymentConfirmResponse;
import com.flashpay.orderapi.payment.gateway.toss.TossPaymentsProperties;
import com.flashpay.orderapi.payment.service.PaymentService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final TossPaymentsProperties tossPaymentsProperties;

    // 결제위젯을 띄울 때 쓰는 클라이언트 키. 원래 브라우저에 공개되는 키라 내려줘도 된다 (시크릿 키는 절대 X)
    @GetMapping("/client-key")
    public Map<String, String> clientKey() {
        return Map.of("clientKey", tossPaymentsProperties.clientKey());
    }

    // 승인 완료 200, 결과를 아직 모르면 202 (클라이언트는 "결제 확인 중" 안내)
    @PostMapping("/confirm")
    public ResponseEntity<PaymentConfirmResponse> confirm(@Valid @RequestBody PaymentConfirmRequest request) {
        PaymentConfirmResponse response = paymentService.confirm(request);
        if (response.paymentStatus() == PaymentStatus.READY) {
            return ResponseEntity.accepted().body(response);
        }
        return ResponseEntity.ok(response);
    }
}
