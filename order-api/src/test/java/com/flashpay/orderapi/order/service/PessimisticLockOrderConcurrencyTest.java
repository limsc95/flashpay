package com.flashpay.orderapi.order.service;

import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "flashpay.stock.strategy=pessimistic")
class PessimisticLockOrderConcurrencyTest extends OrderConcurrencyTest {
}
