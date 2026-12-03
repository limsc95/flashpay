package com.flashpay.orderapi.payment.gateway.toss;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "flashpay.payment.toss")
public record TossPaymentsProperties(
        String baseUrl,
        String clientKey,
        String secretKey,
        Duration connectTimeout,
        Duration readTimeout
) {
}
