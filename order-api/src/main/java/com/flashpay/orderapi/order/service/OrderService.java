package com.flashpay.orderapi.order.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.member.repository.MemberRepository;
import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderResponse;
import com.flashpay.orderapi.order.repository.OrderRepository;
import com.flashpay.orderapi.product.domain.Product;
import com.flashpay.orderapi.product.domain.ProductSaleStatus;
import com.flashpay.orderapi.product.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final MemberRepository memberRepository;
    private final Clock clock;

    // TODO 4번: 같은 idempotencyKey로 만든 주문이 있으면 그대로 반환
    @Transactional
    public OrderResponse createOrder(String idempotencyKey, OrderCreateRequest request) {
        // 락 잡기 전에 끝낼 수 있는 검사는 먼저 한다 (락 보유 시간 줄이기)
        if (!memberRepository.existsById(request.memberId())) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        // 여기서부터 트랜잭션 커밋까지 이 상품 row는 잠긴다
        Product product = productRepository.findByIdForUpdate(request.productId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        if (product.saleStatus(LocalDateTime.now(clock)) == ProductSaleStatus.UPCOMING) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_ON_SALE);
        }

        product.decreaseStock(request.quantity());

        // 금액은 클라이언트 값이 아니라 DB의 현재 가격으로 계산
        Order order = Order.create(
                request.memberId(),
                product.getId(),
                request.quantity(),
                product.getPrice(),
                idempotencyKey
        );
        return OrderResponse.from(orderRepository.save(order));
    }
}
