package com.stockflow.service;

import com.stockflow.exception.PurchaseOrderException;
import com.stockflow.model.*;
import com.stockflow.repository.*;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class PurchaseOrderServiceTest {
    @Mock PurchaseOrderRepository orders;
    @Mock SupplierRepository suppliers;
    @Mock ProductRepository products;
    @Mock StockMovementService movements;
    @InjectMocks PurchaseOrderService service;

    @Test
    void receiptIncreasesStockOnce() {
        Product product = new Product(2L, "LAP", "Laptop", new BigDecimal("899.99"), 30);
        PurchaseOrder order = new PurchaseOrder(new Supplier());
        ReflectionTestUtils.setField(order, "id", 10L);
        order.addItem(product, 4, new BigDecimal("500.00"));
        order.setStatus(PurchaseOrderStatus.ORDERED);
        when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
        when(products.findByIdForUpdate(2L)).thenReturn(Optional.of(product));
        when(orders.saveAndFlush(order)).thenReturn(order);
        assertEquals(PurchaseOrderStatus.RECEIVED, service.updateStatus(10L, PurchaseOrderStatus.RECEIVED).status());
        service.updateStatus(10L, PurchaseOrderStatus.RECEIVED);
        assertEquals(34, product.getQuantity());
        assertNotNull(order.getReceivedAt());
        assertEquals(new BigDecimal("2000.00"), order.getTotal());
        verify(movements, times(1)).record(product, StockMovementType.PURCHASE_RECEIVED, 30, 34, 10L);
        verify(orders, times(1)).saveAndFlush(order);
    }

    @Test
    void pendingPurchaseCannotBeReceived() {
        PurchaseOrder order = new PurchaseOrder(new Supplier());
        when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
        assertEquals(409, assertThrows(PurchaseOrderException.class,
                () -> service.updateStatus(10L, PurchaseOrderStatus.RECEIVED)).getStatus());
        verifyNoInteractions(products, movements);
        verify(orders, never()).saveAndFlush(any());
    }
}
