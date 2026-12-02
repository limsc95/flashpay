package com.flashpay.orderapi.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import com.flashpay.orderapi.global.exception.BusinessException;
import com.flashpay.orderapi.global.exception.ErrorCode;
import com.flashpay.orderapi.member.domain.Member;
import com.flashpay.orderapi.member.repository.MemberRepository;
import com.flashpay.orderapi.order.dto.OrderCreateRequest;
import com.flashpay.orderapi.order.dto.OrderCreateResult;
import com.flashpay.orderapi.order.repository.OrderRepository;
import com.flashpay.orderapi.product.domain.Product;
import com.flashpay.orderapi.product.repository.ProductRepository;
import com.flashpay.orderapi.product.repository.RedisStockRepository;

// 같은 테스트를 재고 차감 방식별로 돌린다
// -> PessimisticLockOrderConcurrencyTest, RedisStockOrderConcurrencyTest
// 로컬 Docker MySQL, Redis를 그대로 쓴다. 5주차에 Testcontainers로 바꿀 예정
// 여러 스레드가 각자 커밋해야 해서 @Transactional 롤백 대신 @AfterEach에서 직접 지운다
@SpringBootTest
@TestPropertySource(properties = "flashpay.sample-data.enabled=false")
abstract class OrderConcurrencyTest {

    @Autowired
    private OrderService orderService;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private RedisStockRepository redisStockRepository;
    @Autowired
    private Clock clock;

    private Long memberId;
    private Long productId;

    @BeforeEach
    void setUp() {
        Member member = Member.create("concurrency-" + UUID.randomUUID() + "@test.com", "동시성테스트");
        memberId = memberRepository.save(member).getId();
    }

    @AfterEach
    void tearDown() {
        if (productId != null) {
            orderRepository.deleteAll(orderRepository.findAllByProductId(productId));
            productRepository.deleteById(productId);
            redisStockRepository.delete(productId);
        }
        memberRepository.deleteById(memberId);
    }

    @Test
    void 재고_50개에_100명이_동시에_주문하면_50건만_성공한다() throws InterruptedException {
        productId = createProductOnSale(50);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger outOfStock = new AtomicInteger();
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        runConcurrently(100, i -> {
            try {
                orderService.createOrder("stock-" + UUID.randomUUID(), request(1));
                success.incrementAndGet();
            } catch (BusinessException e) {
                if (e.getErrorCode() == ErrorCode.OUT_OF_STOCK) {
                    outOfStock.incrementAndGet();
                } else {
                    unexpected.add(e);
                }
            } catch (Exception e) {
                unexpected.add(e);
            }
        });

        assertThat(unexpected).isEmpty();
        assertThat(success.get()).isEqualTo(50);
        assertThat(outOfStock.get()).isEqualTo(50);
        assertThat(stockOf(productId)).isZero();
        assertThat(orderRepository.countByProductId(productId)).isEqualTo(50);
        assertRedisStockMatchesDb();
    }

    @Test
    void 같은_Idempotency_Key로_동시에_10번_요청하면_주문은_1건만_생긴다() throws InterruptedException {
        productId = createProductOnSale(10);
        String sameKey = "same-" + UUID.randomUUID();
        List<OrderCreateResult> results = Collections.synchronizedList(new ArrayList<>());
        List<Throwable> unexpected = Collections.synchronizedList(new ArrayList<>());

        runConcurrently(10, i -> {
            try {
                results.add(orderService.createOrder(sameKey, request(1)));
            } catch (Exception e) {
                unexpected.add(e);
            }
        });

        assertThat(unexpected).isEmpty();
        assertThat(results).hasSize(10);
        assertThat(results).filteredOn(OrderCreateResult::created).hasSize(1);
        assertThat(results.stream().map(r -> r.order().orderId()).distinct()).hasSize(1);
        assertThat(stockOf(productId)).isEqualTo(9);
        assertThat(orderRepository.countByProductId(productId)).isEqualTo(1);
        assertRedisStockMatchesDb();
    }

    private Long createProductOnSale(int stock) {
        Product product = Product.create("동시성 테스트 상품", 10_000, stock, LocalDateTime.now(clock).minusHours(1));
        return productRepository.save(product).getId();
    }

    private OrderCreateRequest request(int quantity) {
        return new OrderCreateRequest(memberId, productId, quantity);
    }

    // Redis 방식일 때만 키가 생긴다. 키가 있으면 DB 재고와 같아야 한다
    private void assertRedisStockMatchesDb() {
        Integer cached = redisStockRepository.get(productId);
        if (cached != null) {
            assertThat(cached).isEqualTo(stockOf(productId));
        }
    }

    private int stockOf(Long id) {
        return productRepository.findById(id).orElseThrow().getStockQuantity();
    }

    // start 래치로 첫 묶음을 한꺼번에 출발시킨다
    private void runConcurrently(int count, IntConsumer task) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(32);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(count);

        for (int i = 0; i < count; i++) {
            int index = i;
            executor.submit(() -> {
                try {
                    start.await();
                    task.accept(index);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        boolean finished = done.await(60, TimeUnit.SECONDS);
        executor.shutdownNow();
        assertThat(finished).as("60초 안에 모든 요청이 끝나야 한다").isTrue();
    }
}
