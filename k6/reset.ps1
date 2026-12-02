# 부하 테스트 전 초기화: 해당 상품의 주문 삭제, 재고 재설정, Redis 재고 키 삭제
# 사용법: .\k6\reset.ps1 -Stock 100 -ProductId 1
param(
    [int]$Stock = 100,
    [long]$ProductId = 1
)

$sql = "DELETE FROM orders WHERE product_id = $ProductId; " +
       "UPDATE product SET stock_quantity = $Stock, sale_start_at = NOW() - INTERVAL 1 HOUR WHERE id = $ProductId;"

docker exec flashpay-mysql mysql -uroot -proot flashpay -e $sql
docker exec flashpay-redis redis-cli DEL "stock:product:$ProductId" | Out-Null

Write-Host "초기화 완료: product $ProductId, stock $Stock"
