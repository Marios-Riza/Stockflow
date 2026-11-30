package com.stockflow.repository;

import com.stockflow.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long>, org.springframework.data.jpa.repository.JpaSpecificationExecutor<Product> {
    java.util.List<Product> findByArchivedFalseOrderByIdAsc();
    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM products WHERE id = :id FOR UPDATE", nativeQuery = true)
    java.util.Optional<Product> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    @org.springframework.data.jpa.repository.Query(value = """
            SELECT EXISTS (SELECT 1 FROM sales_order_items WHERE product_id = :id)
                OR EXISTS (SELECT 1 FROM purchase_order_items WHERE product_id = :id)
            """, nativeQuery = true)
    boolean hasOrderHistory(@org.springframework.data.repository.query.Param("id") Long id);
}
