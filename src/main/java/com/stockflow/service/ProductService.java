package com.stockflow.service;

import com.stockflow.dto.ProductRequest;
import com.stockflow.exception.ProductNotFoundException;
import com.stockflow.exception.DuplicateSkuException;
import com.stockflow.model.Product;
import com.stockflow.repository.ProductRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryService categoryService;

    public ProductService(ProductRepository productRepository, CategoryService categoryService) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
    }

    public List<Product> getProducts() {
        return productRepository.findAll(Sort.by("id"));
    }

    public Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public Product createProduct(ProductRequest request) {
        Product product = new Product(null, normalizeSku(request.sku()), request.name().trim(),
                request.price(), request.quantity());
        product.setDescription(request.description());
        product.setCategory(request.categoryId() == null ? null : categoryService.getCategory(request.categoryId()));
        if (request.lowStockThreshold() != null) {
            product.setLowStockThreshold(request.lowStockThreshold());
        }
        return saveProduct(product);
    }

    @Transactional
    public Product updateProduct(Long id, ProductRequest request) {
        Product product = getProduct(id);
        product.setSku(normalizeSku(request.sku()));
        product.setName(request.name().trim());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
        product.setDescription(request.description());
        product.setCategory(request.categoryId() == null ? null : categoryService.getCategory(request.categoryId()));
        if (request.lowStockThreshold() != null) {
            product.setLowStockThreshold(request.lowStockThreshold());
        }
        return saveProduct(product);
    }

    private String normalizeSku(String sku) {
        return sku.toUpperCase(Locale.ROOT);
    }

    private Product saveProduct(Product product) {
        try {
            return productRepository.saveAndFlush(product);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && "uk_products_sku".equalsIgnoreCase(violation.getConstraintName())) {
                    throw new DuplicateSkuException(product.getSku());
                }
            }
            throw ex;
        }
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = getProduct(id);
        productRepository.delete(product);
    }
}
