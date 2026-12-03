package com.flashpay.orderapi.order.service;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderCreateResult;
import com.flashpay.orderapi.order.dto.OrderResponse;
import com.flashpay.orderapi.order.repository.OrderRepository;

import lombok.RequiredArgsConstructor;

// 멱등성 처리 담당. 트랜잭션을 걸지 않고 OrderCreator를 호출한다
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderCreator orderCreator;
    private final OrderRepository orderRepository;

    public OrderCreateResult createOrder(String idempotencyKey, OrderCreateRequest request) {
        // 1) 재시도 요청이면 저장된 주문을 그대로 돌려준다
        var existing = orderRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return OrderCreateResult.replayed(toReplayResponse(existing.get(), request));
        }

        try {
            return OrderCreateResult.created(orderCreator.create(idempotencyKey, request));
        } catch (DataIntegrityViolationException e) {
            // 2) 같은 키 요청 두 개가 동시에 1)을 통과한 경우.
            //    늦게 온 쪽은 유니크 제약에 걸려 롤백(재고도 원복)되고, 먼저 저장된 주문을 돌려준다
            Order saved = orderRepository.findByIdempotencyKey(idempotencyKey)
                    .orElseThrow(() -> e);
            return OrderCreateResult.replayed(toReplayResponse(saved, request));
        }
    }

    public OrderResponse getOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    private OrderResponse toReplayResponse(Order order, OrderCreateRequest request) {
        if (!order.isSameRequest(request.memberId(), request.productId(), request.quantity())) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
        return OrderResponse.from(order);
    }
}
