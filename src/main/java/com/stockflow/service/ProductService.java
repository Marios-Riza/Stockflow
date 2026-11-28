package com.stockflow.service;

import com.stockflow.model.Product;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProductService {

    public List<Product> getProducts() {
        return List.of(
            new Product(1L, "Laptop", new BigDecimal("899.99"), 15),
            new Product(2L, "Mouse", new BigDecimal("25.00"), 40),
            new Product(3L, "Monitor", new BigDecimal("199.99"), 10)
        );
    }
}
