package com.stockflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "stock_movements")
public class StockMovement {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Snapshot IDs and labels deliberately survive product deletion or renaming.
    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Column(name = "product_sku", nullable = false, length = 50, updatable = false)
    private String productSku;

    @Column(name = "product_name", nullable = false, length = 255, updatable = false)
    private String productName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private StockMovementType type;

    @Column(name = "quantity_before", nullable = false, updatable = false)
    private int quantityBefore;

    @Column(name = "quantity_change", nullable = false, updatable = false)
    private int quantityChange;

    @Column(name = "quantity_after", nullable = false, updatable = false)
    private int quantityAfter;

    @Column(name = "order_id", updatable = false)
    private Long orderId;

    @Column(name = "actor_user_id", updatable = false)
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StockMovement() {}

    public StockMovement(Product product, StockMovementType type, int before, int after, Long orderId, Long actorUserId) {
        this.productId = product.getId();
        this.productSku = product.getSku();
        this.productName = product.getName();
        this.type = type;
        this.quantityBefore = before;
        this.quantityAfter = after;
        this.quantityChange = after - before;
        this.orderId = orderId;
        this.actorUserId = actorUserId;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public String getProductSku() { return productSku; }
    public String getProductName() { return productName; }
    public StockMovementType getType() { return type; }
    public int getQuantityBefore() { return quantityBefore; }
    public int getQuantityChange() { return quantityChange; }
    public int getQuantityAfter() { return quantityAfter; }
    public Long getOrderId() { return orderId; }
    public Long getActorUserId() { return actorUserId; }
    public Instant getCreatedAt() { return createdAt; }
}
