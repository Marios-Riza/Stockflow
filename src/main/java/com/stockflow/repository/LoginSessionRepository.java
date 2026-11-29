package com.stockflow.repository;

import com.stockflow.model.LoginSession;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginSessionRepository extends JpaRepository<LoginSession, String> {
    @Modifying
    @Query("delete from LoginSession s where s.account.id = :id")
    void revokeAll(@Param("id") Long id);

    @Modifying
    @Query("delete from LoginSession s where s.id = :id and s.account.id = :userId")
    void revoke(@Param("id") String id, @Param("userId") Long userId);

    @Modifying
    @Query("delete from LoginSession s where s.account.id = :userId and s.expiresAt <= :now")
    void deleteExpired(@Param("userId") Long userId, @Param("now") Instant now);
}
