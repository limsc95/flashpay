package com.flashpay.orderapi.payment.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.order.domain.Order;
import com.flashpay.orderapi.order.domain.OrderStatus;
import com.flashpay.orderapi.order.repository.OrderRepository;
import com.flashpay.orderapi.payment.domain.Payment;
import com.flashpay.orderapi.payment.dto.PaymentConfirmResponse;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult.Approved;
import com.flashpay.orderapi.payment.repository.PaymentRepository;
import com.flashpay.orderapi.product.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

// 결제 승인 전후의 DB 작업. 각 메서드가 짧은 트랜잭션 하나씩이다
// PG 호출은 여기 들어오지 않는다 (PaymentService에서 트랜잭션 밖에서 호출)
@Service
@RequiredArgsConstructor
public class PaymentTransactionService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final Clock clock;

    // 승인 요청 전: 주문 확인, 금액 검증, 결제(READY) 생성
    @Transactional
    public Long prepare(String paymentOrderId, String paymentKey, long amount) {
        Order order = orderRepository.findByPaymentOrderId(paymentOrderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));

        // 클라이언트가 보낸 금액은 믿지 않는다. 저장된 주문 금액과 비교
        if (order.getAmount() != amount) {
            throw new BusinessException(ErrorCode.PAYMENT_AMOUNT_MISMATCH);
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessException(ErrorCode.ORDER_NOT_PAYABLE);
        }

        try {
            paymentRepository.saveAndFlush(Payment.ready(order.getId(), paymentKey, amount));
        } catch (DataIntegrityViolationException e) {
            // 같은 주문으로 승인 요청이 동시에 두 번 들어온 경우
            throw new BusinessException(ErrorCode.PAYMENT_IN_PROGRESS);
        }
        return order.getId();
    }

    @Transactional
    public PaymentConfirmResponse complete(Long orderId, Approved approved) {
        Order order = getOrder(orderId);
        Payment payment = getPayment(orderId);

        payment.approve(approved.method(), approved.approvedAt());
        order.markPaid();
        // TODO 4주차: 여기서 outbox_event(order.paid) 저장
        return PaymentConfirmResponse.of(order, payment);
    }

    // 승인 실패: 주문, 결제를 실패로 바꾸고 DB 재고 복구
    @Transactional
    public RestoredStock fail(Long orderId) {
        Order order = getOrder(orderId);
        Payment payment = getPayment(orderId);

        payment.fail();
        order.markFailed();
        productRepository.increaseStock(order.getProductId(), order.getQuantity(), LocalDateTime.now(clock));
        return new RestoredStock(order.getProductId(), order.getQuantity());
    }

    @Transactional(readOnly = true)
    public PaymentConfirmResponse find(Long orderId) {
        return PaymentConfirmResponse.of(getOrder(orderId), getPayment(orderId));
    }

    private Order getOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
    }

    private Payment getPayment(Long orderId) {
        return paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new IllegalStateException("결제 정보가 없습니다. orderId=" + orderId));
    }

    public record RestoredStock(Long productId, int quantity) {
    }
}
