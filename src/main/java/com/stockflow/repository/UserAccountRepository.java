package com.stockflow.repository;

import com.stockflow.model.UserAccount;
import com.stockflow.model.UserRole;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmail(String email);
    boolean existsByRole(UserRole role);
    boolean existsByCustomer_Id(Long customerId);
    List<UserAccount> findByRoleNotOrderByIdAsc(UserRole role);

    @Query(value = "SELECT * FROM user_accounts WHERE email = :email FOR UPDATE", nativeQuery = true)
    Optional<UserAccount> findByEmailForUpdate(@Param("email") String email);

    @Query(value = "SELECT * FROM user_accounts WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<UserAccount> findByIdForUpdate(@Param("id") Long id);
}
