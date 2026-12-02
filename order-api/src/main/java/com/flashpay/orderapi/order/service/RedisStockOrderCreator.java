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
import com.flashpay.orderapi.product.cache.ProductInfoCache;
import com.flashpay.orderapi.product.cache.ProductSnapshot;
import com.flashpay.orderapi.product.domain.Product;
import com.flashpay.orderapi.product.repository.ProductRepository;
import com.flashpay.orderapi.product.repository.RedisStockRepository;
import com.flashpay.orderapi.product.repository.StockDecreaseResult;

import lombok.RequiredArgsConstructor;

// Redis에서 재고를 먼저 확보하고, 성공한 요청만 DB에 주문을 저장한다
// 품절 요청은 캐시 + Redis만 거치고 DB는 건드리지 않는다
// flashpay.stock.strategy=redis
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "flashpay.stock.strategy", havingValue = "redis")
public class RedisStockOrderCreator implements OrderCreator {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final MemberRepository memberRepository;
    private final ProductInfoCache productInfoCache;
    private final RedisStockRepository redisStockRepository;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    @Override
    public OrderResponse create(String idempotencyKey, OrderCreateRequest request) {
        // 1) 상품 정보는 로컬 캐시에서 (DB 조회 X)
        ProductSnapshot product = productInfoCache.get(request.productId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        LocalDateTime now = LocalDateTime.now(clock);
        if (!product.isSaleStarted(now)) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_ON_SALE);
        }

        // 2) Redis에서 재고 확보. 품절이면 여기서 끝
        if (decreaseRedisStock(product.id(), request.quantity()) != StockDecreaseResult.DECREASED) {
            throw new BusinessException(ErrorCode.OUT_OF_STOCK);
        }

        // 3) 재고를 확보한 요청만 DB로
        try {
            return transactionTemplate.execute(status -> saveOrder(idempotencyKey, request, product, now));
        } catch (RuntimeException e) {
            // DB 저장이 실패하면(회원 없음, 중복 키 등) Redis에서 가져간 재고를 돌려놓는다
            redisStockRepository.increase(product.id(), request.quantity());
            throw e;
        }
    }

    private StockDecreaseResult decreaseRedisStock(Long productId, int quantity) {
        StockDecreaseResult result = redisStockRepository.tryDecrease(productId, quantity);
        if (result != StockDecreaseResult.NOT_INITIALIZED) {
            return result;
        }
        // 상품의 첫 주문이거나 Redis가 비워진 경우에만 DB 재고로 초기화
        int dbStock = productRepository.findById(productId)
                .map(Product::getStockQuantity)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
        redisStockRepository.initIfAbsent(productId, dbStock);
        return redisStockRepository.tryDecrease(productId, quantity);
    }

    private OrderResponse saveOrder(String idempotencyKey, OrderCreateRequest request, ProductSnapshot product, LocalDateTime now) {
        // 회원 확인은 재고를 확보한 요청만 한다
        if (!memberRepository.existsById(request.memberId())) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }

        int updated = productRepository.decreaseStock(product.id(), request.quantity(), now);
        if (updated == 0) {
            // Redis는 통과했는데 DB 재고가 부족 = 두 재고가 어긋난 상황
            throw new BusinessException(ErrorCode.OUT_OF_STOCK);
        }

        Order order = Order.create(
                request.memberId(),
                product.id(),
                request.quantity(),
                product.price(),
                idempotencyKey
        );
        return OrderResponse.from(orderRepository.save(order));
    }
}
