package com.flashpay.orderapi.product.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;

class ProductTest {

    private final LocalDateTime saleStartAt = LocalDateTime.of(2026, 11, 20, 10, 0);

    @Test
    void 판매_시작_전이면_UPCOMING() {
        Product product = Product.create("키보드", 10_000, 10, saleStartAt);

        assertThat(product.saleStatus(saleStartAt.minusSeconds(1))).isEqualTo(ProductSaleStatus.UPCOMING);
    }

    @Test
    void 판매_시작_시각부터_ON_SALE() {
        Product product = Product.create("키보드", 10_000, 10, saleStartAt);

        assertThat(product.saleStatus(saleStartAt)).isEqualTo(ProductSaleStatus.ON_SALE);
    }

    @Test
    void 재고가_0이면_SOLD_OUT() {
        Product product = Product.create("키보드", 10_000, 0, saleStartAt);

        assertThat(product.saleStatus(saleStartAt.plusHours(1))).isEqualTo(ProductSaleStatus.SOLD_OUT);
    }

    @Test
    void 가격이_음수면_생성할_수_없다() {
        assertThatThrownBy(() -> Product.create("키보드", -1, 10, saleStartAt))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 재고를_차감한다() {
        Product product = Product.create("키보드", 10_000, 10, saleStartAt);

        product.decreaseStock(3);

        assertThat(product.getStockQuantity()).isEqualTo(7);
    }

    @Test
    void 남은_재고를_전부_차감할_수_있다() {
        Product product = Product.create("키보드", 10_000, 3, saleStartAt);

        product.decreaseStock(3);

        assertThat(product.getStockQuantity()).isZero();
    }

    @Test
    void 재고보다_많이_차감하면_OUT_OF_STOCK() {
        Product product = Product.create("키보드", 10_000, 2, saleStartAt);

        assertThatThrownBy(() -> product.decreaseStock(3))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.OUT_OF_STOCK);
        assertThat(product.getStockQuantity()).isEqualTo(2);
    }
}
