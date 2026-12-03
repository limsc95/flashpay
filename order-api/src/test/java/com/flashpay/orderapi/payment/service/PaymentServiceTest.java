package com.flashpay.orderapi.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.member.domain.Member;
import com.flashpay.orderapi.member.repository.MemberRepository;
import com.flashpay.orderapi.order.domain.OrderStatus;
import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderResponse;
import com.flashpay.orderapi.order.repository.OrderRepository;
import com.flashpay.orderapi.order.service.OrderService;
import com.flashpay.orderapi.payment.domain.PaymentStatus;
import com.flashpay.orderapi.payment.dto.PaymentConfirmRequest;
import com.flashpay.orderapi.payment.dto.PaymentConfirmResponse;
import com.flashpay.orderapi.payment.gateway.PaymentGateway;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult;
import com.flashpay.orderapi.payment.repository.PaymentRepository;
import com.flashpay.orderapi.product.domain.Product;
import com.flashpay.orderapi.product.repository.ProductRepository;

// 실제 토스는 호출하지 않고 PaymentGateway를 Mock으로 바꿔서 결과별 처리를 검증한다
@SpringBootTest
@TestPropertySource(properties = {
        "flashpay.sample-data.enabled=false",
        "flashpay.stock.strategy=pessimistic"
})
class PaymentServiceTest {

    @MockitoBean
    private PaymentGateway paymentGateway;

    @Autowired
    private PaymentService paymentService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private Clock clock;

    private Long memberId;
    private Long productId;
    private OrderResponse order;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(
                Member.create("payment-" + UUID.randomUUID() + "@test.com", "결제테스트")).getId();
        productId = productRepository.save(
                Product.create("결제 테스트 상품", 10_000, 10, LocalDateTime.now(clock).minusHours(1))).getId();

        // 수량 2 주문 -> 재고 8
        order = orderService.createOrder("payment-" + UUID.randomUUID(),
                new OrderCreateRequest(memberId, productId, 2)).order();
    }

    @AfterEach
    void tearDown() {
        paymentRepository.findByOrderId(order.orderId()).ifPresent(paymentRepository::delete);
        orderRepository.deleteAll(orderRepository.findAllByProductId(productId));
        productRepository.deleteById(productId);
        memberRepository.deleteById(memberId);
    }

    @Test
    void 승인에_성공하면_주문은_PAID_결제는_DONE() {
        given(paymentGateway.confirm(anyString(), anyString(), anyLong()))
                .willReturn(new PaymentGatewayResult.Approved("카드", LocalDateTime.now(clock)));

        PaymentConfirmResponse response = paymentService.confirm(confirmRequest(order.amount()));

        assertThat(response.orderStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.DONE);
        assertThat(response.method()).isEqualTo("카드");
        assertThat(stock()).isEqualTo(8);
    }

    @Test
    void 승인에_실패하면_주문과_결제는_FAILED_재고는_복구() {
        given(paymentGateway.confirm(anyString(), anyString(), anyLong()))
                .willReturn(new PaymentGatewayResult.Failed("REJECT_CARD_COMPANY", "카드사에서 거절했습니다."));

        assertThatThrownBy(() -> paymentService.confirm(confirmRequest(order.amount())))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.PAYMENT_FAILED);

        assertThat(orderStatus()).isEqualTo(OrderStatus.FAILED);
        assertThat(paymentStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(stock()).isEqualTo(10);
    }

    @Test
    void 결과를_알_수_없으면_결제는_READY_주문은_PENDING으로_남는다() {
        given(paymentGateway.confirm(anyString(), anyString(), anyLong()))
                .willReturn(new PaymentGatewayResult.Unknown("timeout"));

        PaymentConfirmResponse response = paymentService.confirm(confirmRequest(order.amount()));

        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.READY);
        assertThat(response.orderStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(stock()).isEqualTo(8); // 실패로 단정하고 재고를 돌려주면 안 된다
    }

    @Test
    void 금액이_다르면_PG를_호출하지_않는다() {
        assertThatThrownBy(() -> paymentService.confirm(confirmRequest(order.amount() - 1)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.PAYMENT_AMOUNT_MISMATCH);

        verify(paymentGateway, never()).confirm(anyString(), anyString(), anyLong());
    }

    @Test
    void 이미_승인된_주문은_다시_승인할_수_없다() {
        given(paymentGateway.confirm(anyString(), anyString(), anyLong()))
                .willReturn(new PaymentGatewayResult.Approved("카드", LocalDateTime.now(clock)));
        paymentService.confirm(confirmRequest(order.amount()));

        assertThatThrownBy(() -> paymentService.confirm(confirmRequest(order.amount())))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ORDER_NOT_PAYABLE);
    }

    private PaymentConfirmRequest confirmRequest(long amount) {
        return new PaymentConfirmRequest("test-payment-key", order.paymentOrderId(), amount);
    }

    private int stock() {
        return productRepository.findById(productId).orElseThrow().getStockQuantity();
    }

    private OrderStatus orderStatus() {
        return orderRepository.findById(order.orderId()).orElseThrow().getStatus();
    }

    private PaymentStatus paymentStatus() {
        return paymentRepository.findByOrderId(order.orderId()).orElseThrow().getStatus();
    }
}
