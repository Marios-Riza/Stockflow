package com.stockflow.repository;

import com.stockflow.model.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface SupplierRepository extends JpaRepository<Supplier, Long>, JpaSpecificationExecutor<Supplier> {
    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM suppliers WHERE id = :id FOR UPDATE", nativeQuery = true)
    java.util.Optional<Supplier> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
