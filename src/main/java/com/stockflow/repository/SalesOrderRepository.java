package com.stockflow.repository;

import com.stockflow.model.SalesOrder;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SalesOrderRepository extends JpaRepository<SalesOrder, Long>, JpaSpecificationExecutor<SalesOrder> {
    Optional<SalesOrder> findByCustomer_IdAndRequestActorIdAndRequestKey(Long customerId, Long actorId, String key);
    @Query(value = "SELECT * FROM sales_orders WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<SalesOrder> findByIdForUpdate(@Param("id") Long id);
}
