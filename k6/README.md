# 재고 차감 방식 부하 비교 (k6)

재고 100개 상품에 200명이 30초 동안 계속 주문을 넣었을 때,
비관적 락 방식과 Redis 방식의 처리량과 응답 시간을 비교한다.

## 준비

k6 설치 (둘 중 하나)

```powershell
winget install k6 --source winget
```

또는 Docker로 실행 (아래 "실행"의 Docker 명령 사용). 같은 PC에서 돌리면 CPU를 나눠 쓰므로 설치형을 권장한다.

## 실행 순서

방식마다 아래를 반복한다. 방식을 바꿀 때는 `order-api/src/main/resources/application.yml`의
`flashpay.stock.strategy`를 바꾸고 앱을 재시작한다.

```powershell
# 1. 초기화 (주문 삭제, 재고 100, Redis 키 삭제)
.\k6\reset.ps1 -Stock 100 -ProductId 1

# 2. 부하 테스트
k6 run k6\order-flash-sale.js

#    Docker로 실행할 때
docker run --rm -v ${PWD}/k6:/scripts -e BASE_URL=http://host.docker.internal:8080 grafana/k6 run /scripts/order-flash-sale.js

# 3. 결과 확인 (db_stock 0, order_count 100 이어야 정상)
.\k6\check.ps1 -ProductId 1
```

옵션은 환경변수로 바꿀 수 있다: `VUS`, `DURATION`, `PRODUCT_ID`, `MEMBER_ID`, `BASE_URL`

```powershell
k6 run -e VUS=500 -e DURATION=60s k6\order-flash-sale.js
```

첫 실행은 JVM 워밍업 영향이 있으니, 방식마다 2번 돌리고 두 번째 결과를 기록한다.

## 결과

### 1차 측정 (2026-12-02): 재고 100, 200 VUs, 30초

| 항목 | 비관적 락 | Redis (1차 구현) |
| --- | --- | --- |
| 처리량 (http_reqs/s) | 590.6 | 391.7 |
| 평균 응답 시간 | 336ms | 506ms |
| p95 응답 시간 | 486ms | 864ms |
| p99 응답 시간 | 1.00s | 1.58s |
| 주문 성공 (orders_created) | 100 | 100 |
| 품절 응답 (orders_sold_out) | 17,793 | 11,852 |
| 예상 밖 응답 (orders_unexpected) | 0 | 0 |
| 테스트 후 DB 재고 / 주문 수 | 0 / 100 | 0 / 100 |

두 방식 모두 정합성은 지켰지만, **Redis 방식이 오히려 느렸다.**

원인: Redis 1차 구현은 Redis에 가기 전에 회원 확인과 상품 조회를 트랜잭션 없이 각각 실행해서,
품절 요청 하나가 DB 커넥션을 두 번 빌렸다. 비관적 락은 한 트랜잭션에서 커넥션 한 번으로 끝난다.
요청 대부분이 품절인 상황에서 병목은 재고 락이 아니라 **DB 커넥션 풀(10개)** 이었고,
Redis 확인이 DB 조회 뒤에 있어서 그 병목을 피하지 못했다.

### 2차 측정 (2026-12-02): Redis 구조 개선 후, 같은 조건

개선 내용: 상품 정보(가격, 판매 시작 시각)는 10초 로컬 캐시(Caffeine)에서 읽고,
Redis 재고 확인을 맨 앞으로 옮겼다. 회원 확인은 재고를 확보한 요청만 트랜잭션 안에서 한다.
품절 요청은 캐시와 Redis만 거치고 DB를 0번 사용한다.

| 항목 | 비관적 락 | Redis (1차) | Redis (개선) |
| --- | --- | --- | --- |
| 처리량 (http_reqs/s) | 590.6 | 391.7 | **1,527.9** |
| 평균 응답 시간 | 336ms | 506ms | **130ms** |
| p95 응답 시간 | 486ms | 864ms | **218ms** |
| p99 응답 시간 | 1.00s | 1.58s | **335ms** |
| 주문 성공 | 100 | 100 | 100 |
| 테스트 후 DB 재고 / 주문 수 / Redis 재고 | 0 / 100 / - | 0 / 100 / 0 | 0 / 100 / 0 |

- 비관적 락 대비 처리량 약 2.6배, p95 약 55% 감소
- 개선 후 Redis는 두 번 측정해 1,892 req/s와 1,528 req/s가 나왔다. 기준대로 두 번째 값을 기록했다
- 세 경우 모두 주문은 정확히 100건, 재고 0으로 정합성이 지켜졌다

**정리:** 병목은 재고 락이 아니라 DB 커넥션 풀이었다. Redis를 붙이는 것만으로는 효과가 없었고,
요청의 대부분인 품절 요청을 DB 앞에서 끝내도록 순서를 바꾼 것이 핵심이었다.

실행 환경: (CPU, 메모리, OS)
