package com.stockflow.dto;

import com.stockflow.model.StockMovement;
import com.stockflow.model.StockMovementType;
import com.stockflow.model.UserRole;
import java.time.Instant;

public record StockMovementResponse(Long id, Long productId, String productSku, String productName,
        StockMovementType type, int quantityBefore, int quantityChange, int quantityAfter,
        Long orderId, Long actorUserId, Instant createdAt, Actor actor) {
    public record Actor(Long id, String name, String email, UserRole role) {}

    public static StockMovementResponse from(StockMovement m, Actor actor) {
        return new StockMovementResponse(m.getId(), m.getProductId(), m.getProductSku(), m.getProductName(),
                m.getType(), m.getQuantityBefore(), m.getQuantityChange(), m.getQuantityAfter(),
                m.getOrderId(), m.getActorUserId(), m.getCreatedAt(), actor);
    }
}
