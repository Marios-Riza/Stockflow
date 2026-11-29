package com.stockflow.dto;

import com.stockflow.model.PurchaseOrder;
import com.stockflow.model.PurchaseOrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record PurchaseOrderResponse(
        Long id, Long supplierId, PurchaseOrderStatus status, BigDecimal total,
        List<Item> items, Instant createdAt, Instant updatedAt, Instant receivedAt
) {
    public record Item(Long id, Long productId, String sku, String name, int quantity,
                       BigDecimal unitCost, BigDecimal lineTotal) {}

    public static PurchaseOrderResponse from(PurchaseOrder order) {
        return new PurchaseOrderResponse(order.getId(), order.getSupplier().getId(), order.getStatus(),
                order.getTotal(), order.getItems().stream()
                        .map(item -> new Item(item.getId(), item.getProductId(),
                                item.getProductSku(), item.getProductName(), item.getQuantity(),
                                item.getUnitCost(), item.getLineTotal()))
                        .toList(), order.getCreatedAt(), order.getUpdatedAt(), order.getReceivedAt());
    }
}
