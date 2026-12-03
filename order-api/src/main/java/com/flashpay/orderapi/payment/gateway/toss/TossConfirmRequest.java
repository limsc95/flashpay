package com.flashpay.orderapi.payment.gateway.toss;

public record TossConfirmRequest(String paymentKey, String orderId, long amount) {
}
