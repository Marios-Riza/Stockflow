package com.stockflow.repository;

import com.stockflow.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface CustomerRepository extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {
    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM customers WHERE id = :id FOR UPDATE", nativeQuery = true)
    java.util.Optional<Customer> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
}
