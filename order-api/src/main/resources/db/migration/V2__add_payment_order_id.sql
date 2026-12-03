-- PG(토스페이먼츠)에 넘길 결제용 주문번호
-- DB id를 그대로 쓰면 DB를 초기화했을 때 같은 번호가 다시 나와서 PG에서 중복 주문번호로 거절된다
ALTER TABLE orders ADD COLUMN payment_order_id VARCHAR(64) NULL AFTER idempotency_key;

UPDATE orders SET payment_order_id = CONCAT('legacy-', id) WHERE payment_order_id IS NULL;

ALTER TABLE orders MODIFY payment_order_id VARCHAR(64) NOT NULL;
ALTER TABLE orders ADD CONSTRAINT uk_orders_payment_order_id UNIQUE (payment_order_id);
