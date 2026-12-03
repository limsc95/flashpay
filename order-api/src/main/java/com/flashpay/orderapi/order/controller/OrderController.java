package com.flashpay.orderapi.order.controller;

import java.net.URI;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderCreateResult;
import com.flashpay.orderapi.order.dto.OrderResponse;
import com.flashpay.orderapi.order.service.OrderService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    // 클라이언트가 요청마다 UUID 같은 키를 만들어 보내고, 재시도할 때는 같은 키를 그대로 보낸다
    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency-Key 헤더가 비어 있습니다.")
            @Size(max = 64, message = "Idempotency-Key는 64자 이하여야 합니다.")
            String idempotencyKey,
            @Valid @RequestBody OrderCreateRequest request) {

        OrderCreateResult result = orderService.createOrder(idempotencyKey, request);
        OrderResponse order = result.order();

        // 새로 만들었으면 201, 같은 키 재요청이면 기존 주문을 200으로
        if (result.created()) {
            return ResponseEntity.created(URI.create("/orders/" + order.orderId())).body(order);
        }
        return ResponseEntity.ok(order);
    }

    // 결제 후 주문 상태 확인용
    @GetMapping("/{orderId}")
    public OrderResponse getOrder(@PathVariable Long orderId) {
        return orderService.getOrder(orderId);
    }
}
