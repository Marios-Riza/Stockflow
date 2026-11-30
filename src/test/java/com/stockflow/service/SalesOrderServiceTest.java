package com.stockflow.service;

import com.stockflow.dto.SalesOrderRequest;
import com.stockflow.exception.SalesOrderException;
import com.stockflow.model.*;
import com.stockflow.repository.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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
class SalesOrderServiceTest {
    @Mock SalesOrderRepository orders;
    @Mock CustomerRepository customers;
    @Mock ProductRepository products;
    @Mock StockMovementService movements;
    @InjectMocks SalesOrderService service;

    Customer customer;
    Product product;

    @BeforeEach
    void setUp() {
        customer = new Customer();
        ReflectionTestUtils.setField(customer, "id", 1L);
        product = new Product(2L, "LAP", "Laptop", new BigDecimal("899.99"), 30);
    }

    private SalesOrderRequest request(int quantity) {
        return new SalesOrderRequest(1L, List.of(new SalesOrderRequest.Item(2L, quantity)));
    }
    private void stubCustomer() {
        when(customers.findByIdForUpdate(1L)).thenReturn(Optional.of(customer));
    }
    private void stubProduct() {
        when(products.findByIdForUpdate(2L)).thenReturn(Optional.of(product));
    }
    private void stubSave() {
        when(orders.saveAndFlush(any(SalesOrder.class))).thenAnswer(invocation -> {
            SalesOrder order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", 10L);
            return order;
        });
    }

    @Test
    void rejectsInsufficientStock() {
        stubCustomer();
        stubProduct();
        SalesOrderException ex = assertThrows(SalesOrderException.class,
                () -> service.create(request(50), 3L, null));
        assertEquals(409, ex.getStatus());
        assertEquals(30, product.getQuantity());
        verifyNoInteractions(orders, movements);
    }

    @Test
    void successfulSaleReservesStockAndRecordsMovement() {
        stubCustomer();
        stubProduct();
        stubSave();
        var result = service.create(request(2), 3L, null);
        assertEquals(10L, result.id());
        assertEquals(SalesOrderStatus.PENDING, result.status());
        assertEquals(new BigDecimal("1799.98"), result.total());
        assertEquals(28, product.getQuantity());
        verify(movements).record(product, StockMovementType.SALE_RESERVED, 30, 28, 10L);
    }

    @Test
    void archivedProductCannotBeOrdered() {
        stubCustomer();
        stubProduct();
        product.setArchived(true);
        assertEquals(409, assertThrows(SalesOrderException.class,
                () -> service.create(request(1), 3L, null)).getStatus());
        verifyNoInteractions(orders, movements);
    }

    @Test
    void duplicateProductLinesAreRejected() {
        stubCustomer();
        var duplicate = new SalesOrderRequest(1L, List.of(new SalesOrderRequest.Item(2L, 1),
                new SalesOrderRequest.Item(2L, 2)));
        assertEquals(400, assertThrows(SalesOrderException.class,
                () -> service.create(duplicate, 3L, null)).getStatus());
        verifyNoInteractions(products, orders, movements);
    }

    @Test
    void idempotentRetryDoesNotTouchStock() {
        stubCustomer();
        SalesOrder existing = new SalesOrder(customer);
        existing.addItem(product, 2);
        ReflectionTestUtils.setField(existing, "id", 10L);
        when(orders.findByCustomer_IdAndRequestActorIdAndRequestKey(1L, 3L, "key")).thenReturn(Optional.of(existing));
        assertEquals(10L, service.create(request(2), 3L, "key").id());
        verifyNoInteractions(products, movements);
        verify(orders, never()).saveAndFlush(any());
    }

    @Test
    void sameKeyWithDifferentItemsIsRejected() {
        stubCustomer();
        SalesOrder existing = new SalesOrder(customer);
        existing.addItem(product, 2);
        when(orders.findByCustomer_IdAndRequestActorIdAndRequestKey(1L, 3L, "key")).thenReturn(Optional.of(existing));
        assertEquals(409, assertThrows(SalesOrderException.class,
                () -> service.create(request(3), 3L, "key")).getStatus());
        verifyNoInteractions(products, movements);
    }

    @Test
    void cancellationRestoresStockOnlyOnce() {
        SalesOrder order = new SalesOrder(customer);
        order.addItem(product, 2);
        ReflectionTestUtils.setField(order, "id", 10L);
        product.setQuantity(28);
        when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
        stubProduct();
        stubSave();
        service.updateStatus(10L, SalesOrderStatus.CANCELLED);
        service.updateStatus(10L, SalesOrderStatus.CANCELLED);
        assertEquals(30, product.getQuantity());
        verify(movements, times(1)).record(product, StockMovementType.SALE_CANCELLED, 28, 30, 10L);
        verify(orders, times(1)).saveAndFlush(order);
    }

    @Test
    void pendingOrderCannotSkipToDelivered() {
        SalesOrder order = new SalesOrder(customer);
        when(orders.findByIdForUpdate(10L)).thenReturn(Optional.of(order));
        assertEquals(409, assertThrows(SalesOrderException.class,
                () -> service.updateStatus(10L, SalesOrderStatus.DELIVERED)).getStatus());
        verifyNoInteractions(products, movements);
        verify(orders, never()).saveAndFlush(any());
    }
}
