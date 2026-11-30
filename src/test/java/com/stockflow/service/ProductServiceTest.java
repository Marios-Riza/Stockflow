package com.stockflow.service;

import com.stockflow.dto.ProductRequest;
import com.stockflow.exception.SalesOrderException;
import com.stockflow.model.Product;
import com.stockflow.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {
    @Mock ProductRepository products;
    @Mock CategoryService categories;
    @Mock StockMovementService movements;
    @InjectMocks ProductService service;

    @Test
    void staleVersionRejectsEditBeforeMutation() {
        Product p = new Product(2L, "LAP", "Laptop", new BigDecimal("899.99"), 28);
        when(products.findByIdForUpdate(2L)).thenReturn(Optional.of(p));
        ProductRequest edit = new ProductRequest("LAP", "Laptop", p.getPrice(), 30, null, 5, null, 1L);
        assertEquals(409, assertThrows(SalesOrderException.class,
                () -> service.updateProduct(2L, edit)).getStatus());
        assertEquals(28, p.getQuantity());
        verify(products, never()).saveAndFlush(any());
        verifyNoInteractions(categories, movements);
    }

    @Test
    void productWithHistoryCannotBeDeleted() {
        Product p = new Product(2L, "LAP", "Laptop", new BigDecimal("899.99"), 28);
        when(products.findByIdForUpdate(2L)).thenReturn(Optional.of(p));
        when(products.hasOrderHistory(2L)).thenReturn(true);
        assertEquals(409, assertThrows(SalesOrderException.class, () -> service.deleteProduct(2L)).getStatus());
        verify(products, never()).delete(any(Product.class));
        verifyNoInteractions(movements);
    }
}
