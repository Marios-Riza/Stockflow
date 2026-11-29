package com.stockflow.security;

import com.stockflow.repository.LoginSessionRepository;
import java.time.Instant;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionVerifier {
    private final LoginSessionRepository sessions;
    public SessionVerifier(LoginSessionRepository sessions) { this.sessions = sessions; }

    @Transactional(readOnly = true)
    public boolean isValid(Jwt jwt) {
        if (jwt.getId() == null || jwt.getSubject() == null) return false;
        return sessions.findById(jwt.getId()).filter(s -> {
            var account = s.getAccount();
            var customer = account.getCustomer();
            return s.getExpiresAt().isAfter(Instant.now())
                    && account.isActive()
                    && account.getId().toString().equals(jwt.getSubject())
                    && account.getRole().name().equals(jwt.getClaimAsString("role"))
                    && (customer == null || customer.isActive());
        }).isPresent();
    }
}
