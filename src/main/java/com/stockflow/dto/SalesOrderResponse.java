package com.stockflow.dto;

import com.stockflow.model.SalesOrder;
import com.stockflow.model.SalesOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record SalesOrderResponse(
        Long id, Long customerId, SalesOrderStatus status, BigDecimal total,
        List<Item> items, Instant createdAt, Instant updatedAt
) {
    public record Item(Long id, Long productId, String sku, String name, int quantity,
                       BigDecimal unitPrice, BigDecimal lineTotal) {}

    public static SalesOrderResponse from(SalesOrder order) {
        return new SalesOrderResponse(order.getId(), order.getCustomer().getId(), order.getStatus(),
                order.getTotal(), order.getItems().stream()
                        .map(item -> new Item(item.getId(), item.getProductId(),
                                item.getProductSku(), item.getProductName(), item.getQuantity(),
                                item.getUnitPrice(), item.getLineTotal()))
                        .toList(), order.getCreatedAt(), order.getUpdatedAt());
    }
}
