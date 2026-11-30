package com.stockflow.service;

import com.stockflow.dto.ProductRequest;
import com.stockflow.exception.ProductNotFoundException;
import com.stockflow.exception.DuplicateSkuException;
import com.stockflow.model.Product;
import com.stockflow.model.StockMovementType;
import com.stockflow.repository.ProductRepository;
import java.util.List;
import java.util.Set;
import java.math.BigDecimal;
import com.stockflow.dto.ProductPage;
import com.stockflow.exception.InvalidSearchException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final StockMovementService stockMovements;

    public ProductService(ProductRepository productRepository, CategoryService categoryService,
                          StockMovementService stockMovements) {
        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.stockMovements = stockMovements;
    }

    public List<Product> getProducts() {
        return productRepository.findByArchivedFalseOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public ProductPage search(String q, Long categoryId, BigDecimal minPrice, BigDecimal maxPrice,
                              Boolean lowStock, Boolean archived, int page, int size, String sort, String direction) {
        if (page < 0 || size < 1 || size > 100)
            throw new InvalidSearchException("Page must be nonnegative and size must be between 1 and 100");
        if (!Set.of("id", "name", "sku", "price", "quantity", "createdAt", "updatedAt").contains(sort))
            throw new InvalidSearchException("Unsupported sort field");
        if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction))
            throw new InvalidSearchException("Direction must be asc or desc");
        if ((categoryId != null && categoryId <= 0) ||
                (minPrice != null && minPrice.signum() < 0) ||
                (maxPrice != null && maxPrice.signum() < 0) ||
                (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0))
            throw new InvalidSearchException("Invalid category or price range");
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (archived != null) filters.add(cb.equal(root.get("archived"), archived));
            if (q != null && !q.isBlank()) {
                String term = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                filters.add(cb.or(cb.like(cb.lower(root.get("name")), term, '!'),
                        cb.like(cb.lower(root.get("sku")), term, '!')));
            }
            if (categoryId != null) filters.add(cb.equal(root.get("category").get("id"), categoryId));
            if (minPrice != null) filters.add(cb.ge(root.<BigDecimal>get("price"), minPrice));
            if (maxPrice != null) filters.add(cb.le(root.<BigDecimal>get("price"), maxPrice));
            if (lowStock != null) {
                Predicate low = cb.le(root.<Integer>get("quantity"), root.<Integer>get("lowStockThreshold"));
                filters.add(lowStock ? low : cb.not(low));
            }
            return cb.and(filters.toArray(Predicate[]::new));
        };
        Sort ordering = Sort.by(Sort.Direction.fromString(direction), sort);
        if (!"id".equals(sort)) ordering = ordering.and(Sort.by("id"));
        var result = productRepository.findAll(spec, PageRequest.of(page, size, ordering));
        return new ProductPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    public Product getProduct(Long id) {
        return productRepository.findById(id).filter(product -> !product.isArchived())
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public Product setArchived(Long id, boolean archived) {
        Product product = getProductForUpdate(id);
        product.setArchived(archived);
        return saveProduct(product);
    }

    private Product getProductForUpdate(Long id) {
        return productRepository.findByIdForUpdate(id)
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
        Product saved = saveProduct(product);
        stockMovements.record(saved, StockMovementType.INITIAL_STOCK, 0, saved.getQuantity(), null);
        return saved;
    }

    @Transactional
    public Product updateProduct(Long id, ProductRequest request) {
        Product product = getProductForUpdate(id);
        if (request.version() == null)
            throw new com.stockflow.exception.SalesOrderException(428, "Product version required; reload before editing");
        if (request.version() != product.getVersion())
            throw new com.stockflow.exception.SalesOrderException(409, "Product changed since you opened it. Close the editor, refresh and try again.");
        int previousQuantity = product.getQuantity();
        product.setSku(normalizeSku(request.sku()));
        product.setName(request.name().trim());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
        product.setDescription(request.description());
        product.setCategory(request.categoryId() == null ? null : categoryService.getCategory(request.categoryId()));
        if (request.lowStockThreshold() != null) {
            product.setLowStockThreshold(request.lowStockThreshold());
        }
        Product saved = saveProduct(product);
        if (previousQuantity != saved.getQuantity()) {
            stockMovements.record(saved, StockMovementType.MANUAL_ADJUSTMENT,
                    previousQuantity, saved.getQuantity(), null);
        }
        return saved;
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
        Product product = getProductForUpdate(id);
        // Order creation also locks this product row, so the history check and deletion
        // cannot race with an application-created sales or purchase order.
        if (productRepository.hasOrderHistory(id)) {
            throw new com.stockflow.exception.SalesOrderException(409,
                    "This product cannot be deleted because it is linked to sales or purchase orders, including cancelled orders.");
        }
        try {
            productRepository.delete(product);
            productRepository.flush();
            stockMovements.record(product, StockMovementType.PRODUCT_DELETED, product.getQuantity(), 0, null);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && ("fk_sales_order_items_product".equalsIgnoreCase(violation.getConstraintName())
                        || "fk_purchase_order_items_product".equalsIgnoreCase(violation.getConstraintName()))) {
                    throw new com.stockflow.exception.SalesOrderException(409, "Product is referenced by order history");
                }
            }
            throw ex;
        }
    }
}
