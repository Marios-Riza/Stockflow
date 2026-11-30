package com.stockflow.model;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProductTest {
    @Test
    void productIsLowStockAtThreshold() {
        Product product = new Product(1L, "PRD-1", "Laptop", new BigDecimal("899.99"), 5);
        product.setLowStockThreshold(5);
        assertTrue(product.isLowStock());
        product.setQuantity(6);
        assertFalse(product.isLowStock());
        product.setQuantity(0);
        assertTrue(product.isLowStock());
    }

    @Test
    void salesItemSnapshotsOriginalPriceAndName() {
        Product product = new Product(1L, "PRD-1", "Laptop", new BigDecimal("899.99"), 5);
        SalesOrder order = new SalesOrder(new Customer());
        order.addItem(product, 2);
        product.setPrice(new BigDecimal("1000.00"));
        product.setName("New laptop");
        assertEquals(new BigDecimal("1799.98"), order.getTotal());
        assertEquals("Laptop", order.getItems().getFirst().getProductName());
        assertEquals(new BigDecimal("899.99"), order.getItems().getFirst().getUnitPrice());
        assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
    }
}
