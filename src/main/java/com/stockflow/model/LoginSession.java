package com.stockflow.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "login_sessions")
public class LoginSession {
    @Id @Column(length = 36)
    private String id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private UserAccount account;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected LoginSession() {}
    public LoginSession(String id, UserAccount account, Instant expiresAt) {
        this.id = id;
        this.account = account;
        this.expiresAt = expiresAt;
    }
    public UserAccount getAccount() { return account; }
    public Instant getExpiresAt() { return expiresAt; }
}
