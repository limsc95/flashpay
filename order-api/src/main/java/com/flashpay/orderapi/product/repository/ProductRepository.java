package com.flashpay.orderapi.product.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.flashpay.orderapi.product.domain.Product;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // SELECT ... FOR UPDATE. 같은 상품을 조회하는 다른 트랜잭션은 이 트랜잭션이 끝날 때까지 대기
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    // 재고가 충분할 때만 차감. 반환값 0이면 재고 부족(또는 상품 없음)
    // SELECT 없이 UPDATE 한 번으로 끝나서 락을 잡는 시간이 짧다
    @Modifying
    @Query("""
            update Product p
               set p.stockQuantity = p.stockQuantity - :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :id
               and p.stockQuantity >= :quantity
            """)
    int decreaseStock(@Param("id") Long id, @Param("quantity") int quantity, @Param("now") LocalDateTime now);

    // 결제 실패, 주문 만료, 취소 시 재고 복구
    @Modifying
    @Query("""
            update Product p
               set p.stockQuantity = p.stockQuantity + :quantity,
                   p.version = p.version + 1,
                   p.updatedAt = :now
             where p.id = :id
            """)
    int increaseStock(@Param("id") Long id, @Param("quantity") int quantity, @Param("now") LocalDateTime now);
}
