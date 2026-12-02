// 선착순 주문 부하 테스트
// 재고 N개 상품에 VUS명이 DURATION 동안 계속 주문을 넣는다
// 201(주문 성공)은 정확히 재고 수만큼, 나머지는 전부 409(품절)여야 한다
import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const PRODUCT_ID = Number(__ENV.PRODUCT_ID || 1);
const MEMBER_ID = Number(__ENV.MEMBER_ID || 1);
const RUN_ID = __ENV.RUN_ID || `${Date.now()}`;

// 409(품절)도 정상 응답으로 본다. 안 하면 http_req_failed에 품절이 전부 실패로 잡힌다
http.setResponseCallback(http.expectedStatuses(201, 409));

const ordersCreated = new Counter('orders_created');     // 201
const ordersSoldOut = new Counter('orders_sold_out');    // 409
const ordersUnexpected = new Counter('orders_unexpected'); // 그 외 (500, 타임아웃 등)

export const options = {
    scenarios: {
        flash_sale: {
            executor: 'constant-vus',
            vus: Number(__ENV.VUS || 200),
            duration: __ENV.DURATION || '30s',
        },
    },
    // 예상 밖 응답이 하나라도 있으면 실패로 표시
    thresholds: {
        orders_unexpected: ['count==0'],
    },
    summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
};

export default function () {
    const res = http.post(
        `${BASE_URL}/orders`,
        JSON.stringify({ memberId: MEMBER_ID, productId: PRODUCT_ID, quantity: 1 }),
        {
            headers: {
                'Content-Type': 'application/json',
                // 요청마다 다른 키 (같은 키면 멱등성 처리로 재주문이 막힌다)
                'Idempotency-Key': `k6-${RUN_ID}-${__VU}-${__ITER}`,
            },
            tags: { name: 'POST /orders' },
        },
    );

    if (res.status === 201) {
        ordersCreated.add(1);
    } else if (res.status === 409) {
        ordersSoldOut.add(1);
    } else {
        ordersUnexpected.add(1);
    }

    check(res, { '201 또는 409': (r) => r.status === 201 || r.status === 409 });
}
