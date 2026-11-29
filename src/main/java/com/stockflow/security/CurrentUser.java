package com.stockflow.security;

import com.stockflow.exception.AuthException;
import com.stockflow.model.UserAccount;
import com.stockflow.model.UserRole;
import com.stockflow.repository.UserAccountRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CurrentUser {
    private final UserAccountRepository users;
    public CurrentUser(UserAccountRepository users) { this.users = users; }

    @Transactional(readOnly = true)
    public Long customerId(Jwt jwt) {
        if (jwt == null) throw new AuthException(401, "Authentication required");
        UserAccount account = users.findById(Long.valueOf(jwt.getSubject()))
                .orElseThrow(() -> new AuthException(401, "Account unavailable"));
        if (!account.isActive()) throw new AuthException(403, "Account inactive");
        if (account.getRole() != UserRole.CUSTOMER) return null;
        if (account.getCustomer() == null || !account.getCustomer().isActive())
            throw new AuthException(403, "Customer inactive");
        return account.getCustomer().getId();
    }

    public void requireOwner(Long owner, Long actual) {
        if (owner != null && !owner.equals(actual))
            throw new AuthException(403, "Access denied");
    }
}
