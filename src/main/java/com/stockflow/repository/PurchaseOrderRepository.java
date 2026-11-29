package com.stockflow.repository;

import com.stockflow.model.PurchaseOrder;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long>, JpaSpecificationExecutor<PurchaseOrder> {
    @Query(value = "SELECT * FROM purchase_orders WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<PurchaseOrder> findByIdForUpdate(@Param("id") Long id);
}
