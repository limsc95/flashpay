package com.flashpay.orderapi.payment.gateway.toss;

import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

import com.flashpay.orderapi.payment.gateway.PaymentGateway;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult.Approved;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult.Failed;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult.Unknown;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class TossPaymentsGateway implements PaymentGateway {

    // 4xx지만 실제로는 승인됐을 수도 있는 코드. 실패로 처리하지 않고 조회로 확인해야 한다
    private static final Set<String> RESULT_UNKNOWN_CODES = Set.of("ALREADY_PROCESSED_PAYMENT");

    private final TossPaymentsApi tossPaymentsApi;

    @Override
    public PaymentGatewayResult confirm(String paymentKey, String paymentOrderId, long amount) {
        try {
            // 같은 주문은 항상 같은 키 -> 재시도해도 토스가 첫 응답을 돌려줘서 이중 승인이 안 된다
            TossPaymentResponse response = tossPaymentsApi.confirm(
                    "confirm-" + paymentOrderId,
                    new TossConfirmRequest(paymentKey, paymentOrderId, amount)
            );
            return new Approved(response.method(), response.approvedAt().toLocalDateTime());

        } catch (HttpClientErrorException e) {
            TossErrorResponse error = e.getResponseBodyAs(TossErrorResponse.class);
            String code = error == null ? "UNKNOWN" : error.code();
            String message = error == null ? e.getMessage() : error.message();
            log.info("toss confirm rejected: orderId={}, code={}, message={}", paymentOrderId, code, message);

            if (RESULT_UNKNOWN_CODES.contains(code)) {
                return new Unknown(code);
            }
            return new Failed(code, message);

        } catch (HttpServerErrorException | ResourceAccessException e) {
            // 5xx, 타임아웃: 승인이 됐을 수도 있다
            log.warn("toss confirm result unknown: orderId={}, reason={}", paymentOrderId, e.getMessage());
            return new Unknown(e.getMessage());
        }
    }
}
