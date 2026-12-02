package com.flashpay.orderapi.product.cache;

import java.time.Duration;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.flashpay.orderapi.product.repository.ProductRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

// 상품 정보 로컬 캐시. 같은 상품에 요청이 몰려도 DB 조회는 10초에 한 번
// 가격이나 판매 시작 시각을 바꾸면 최대 10초 늦게 반영된다
@Component
public class ProductInfoCache {

    private final ProductRepository productRepository;
    private final Cache<Long, ProductSnapshot> cache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(10))
            .maximumSize(1_000)
            .build();

    public ProductInfoCache(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    // 없는 상품이면 null을 캐시하지 않고 empty
    public Optional<ProductSnapshot> get(Long productId) {
        return Optional.ofNullable(cache.get(productId, id ->
                productRepository.findById(id).map(ProductSnapshot::from).orElse(null)));
    }
}
