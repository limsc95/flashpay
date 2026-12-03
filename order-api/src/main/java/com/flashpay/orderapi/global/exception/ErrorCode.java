package com.flashpay.orderapi.global.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // 400: 요청 자체가 잘못됨
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "잘못된 요청입니다."),
    PAYMENT_AMOUNT_MISMATCH(HttpStatus.BAD_REQUEST, "결제 금액이 주문 금액과 다릅니다."),
    PAYMENT_FAILED(HttpStatus.BAD_REQUEST, "결제 승인에 실패했습니다."),

    // 404: 대상이 없음
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."),
    PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다."),

    // 409: 요청은 맞는데 지금 상품 상태 때문에 처리할 수 없음
    PRODUCT_NOT_ON_SALE(HttpStatus.CONFLICT, "아직 판매가 시작되지 않은 상품입니다."),
    OUT_OF_STOCK(HttpStatus.CONFLICT, "재고가 부족합니다."),
    ORDER_NOT_PAYABLE(HttpStatus.CONFLICT, "결제할 수 없는 주문 상태입니다."),
    PAYMENT_IN_PROGRESS(HttpStatus.CONFLICT, "이미 결제 승인이 진행 중인 주문입니다."),

    // 422: 같은 멱등성 키로 내용이 다른 주문을 보냄
    IDEMPOTENCY_KEY_REUSED(HttpStatus.UNPROCESSABLE_ENTITY, "이미 다른 주문에 사용된 Idempotency-Key입니다.");

    private final HttpStatus status;
    private final String message;
}
