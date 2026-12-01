package com.flashpay.orderapi.order.dto;

// created=false면 같은 키로 이미 만들어진 주문을 돌려준 경우
public record OrderCreateResult(OrderResponse order, boolean created) {

    public static OrderCreateResult created(OrderResponse order) {
        return new OrderCreateResult(order, true);
    }

    public static OrderCreateResult replayed(OrderResponse order) {
        return new OrderCreateResult(order, false);
    }
}
