package com.flashpay.orderapi.order.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.flashpay.orderapi.order.domain.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    Optional<Order> findByPaymentOrderId(String paymentOrderId);

    long countByProductId(Long productId);

    List<Order> findAllByProductId(Long productId);
}
