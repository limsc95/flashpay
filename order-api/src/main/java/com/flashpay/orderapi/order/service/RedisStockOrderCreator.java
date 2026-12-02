package com.flashpay.orderapi.order.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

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
import com.flashpay.orderapi.product.repository.RedisStockRepository;

import lombok.RequiredArgsConstructor;

// Redis에서 재고를 먼저 확보하고, 성공한 요청만 DB에 주문을 저장한다
// flashpay.stock.strategy=redis
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "flashpay.stock.strategy", havingValue = "redis")
public class RedisStockOrderCreator implements OrderCreator {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final MemberRepository memberRepository;
    private final RedisStockRepository redisStockRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Override
    public OrderResponse create(String idempotencyKey, OrderCreateRequest request) {
        if (!memberRepository.existsById(request.memberId())) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        // 락 없이 조회. 판매 상태와 가격 확인용
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        LocalDateTime now = LocalDateTime.now(clock);
        if (product.saleStatus(now) == ProductSaleStatus.UPCOMING) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_ON_SALE);
        }

        // 재고가 없으면 여기서 바로 끝. 품절 이후 요청은 DB까지 안 간다
        if (!redisStockRepository.tryDecrease(product.getId(), request.quantity(), product.getStockQuantity())) {
            throw new BusinessException(ErrorCode.OUT_OF_STOCK);
        }

        try {
            return transactionTemplate.execute(status -> saveOrder(idempotencyKey, request, product, now));
        } catch (RuntimeException e) {
            // DB 저장이 실패하면(중복 키 포함) Redis에서 가져간 재고를 돌려놓는다
            redisStockRepository.increase(product.getId(), request.quantity());
            throw e;
        }
    }

    private OrderResponse saveOrder(String idempotencyKey, OrderCreateRequest request, Product product, LocalDateTime now) {
        int updated = productRepository.decreaseStock(product.getId(), request.quantity(), now);
        if (updated == 0) {
            // Redis는 통과했는데 DB 재고가 부족 = 두 재고가 어긋난 상황
            throw new BusinessException(ErrorCode.OUT_OF_STOCK);
        }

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
