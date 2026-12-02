# 부하 테스트 후 확인: DB 재고, 주문 수, Redis 재고
# 사용법: .\k6\check.ps1 -ProductId 1
param(
    [long]$ProductId = 1
)

docker exec flashpay-mysql mysql -uroot -proot flashpay -e "SELECT stock_quantity AS db_stock, (SELECT COUNT(*) FROM orders WHERE product_id = $ProductId) AS order_count FROM product WHERE id = $ProductId;"
$redis = docker exec flashpay-redis redis-cli GET "stock:product:$ProductId"
Write-Host "redis_stock: $redis"
