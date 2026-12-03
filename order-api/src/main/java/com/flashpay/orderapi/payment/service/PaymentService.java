package com.flashpay.orderapi.payment.service;

import org.springframework.stereotype.Service;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.payment.dto.PaymentConfirmRequest;
import com.flashpay.orderapi.payment.dto.PaymentConfirmResponse;
import com.flashpay.orderapi.payment.gateway.PaymentGateway;
import com.flashpay.orderapi.payment.gateway.PaymentGatewayResult;
import com.flashpay.orderapi.payment.service.PaymentTransactionService.RestoredStock;
import com.flashpay.orderapi.product.stock.StockCache;

import lombok.RequiredArgsConstructor;

// 결제 승인 흐름: DB(준비) -> PG 승인 호출 -> DB(결과 반영)
// PG 호출은 몇 초씩 걸릴 수 있어서 트랜잭션 밖에서 한다. 안에서 하면 그동안 DB 커넥션을 붙잡고 있게 된다
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentTransactionService paymentTransactionService;
    private final PaymentGateway paymentGateway;
    private final StockCache stockCache;

    public PaymentConfirmResponse confirm(PaymentConfirmRequest request) {
        Long orderId = paymentTransactionService.prepare(request.orderId(), request.paymentKey(), request.amount());

        PaymentGatewayResult result = paymentGateway.confirm(request.paymentKey(), request.orderId(), request.amount());

        return switch (result) {
            case PaymentGatewayResult.Approved approved -> paymentTransactionService.complete(orderId, approved);

            case PaymentGatewayResult.Failed failed -> {
                RestoredStock restored = paymentTransactionService.fail(orderId);
                stockCache.restore(restored.productId(), restored.quantity());
                throw new BusinessException(ErrorCode.PAYMENT_FAILED, failed.message());
            }

            // 승인 여부를 모름. 결제는 READY로 남겨두고 나중에 조회로 확정한다 (6번 작업)
            case PaymentGatewayResult.Unknown unknown -> paymentTransactionService.find(orderId);
        };
    }
}
