package com.stockflow.service;

import com.stockflow.dto.AuthDtos;
import com.stockflow.dto.CustomerRequest;
import com.stockflow.exception.AuthException;
import com.stockflow.model.*;
import com.stockflow.repository.*;
import com.stockflow.security.SecurityConfig;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserAccountRepository users;
    private final LoginSessionRepository sessions;
    private final CustomerService customers;
    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final String dummyHash;

    public AuthService(UserAccountRepository users, LoginSessionRepository sessions,
                       CustomerService customers, CustomerRepository customerRepository,
                       PasswordEncoder passwords, JwtEncoder encoder) {
        this.users = users;
        this.sessions = sessions;
        this.customers = customers;
        this.customerRepository = customerRepository;
        this.passwords = passwords;
        this.encoder = encoder;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AuthDtos.Account register(AuthDtos.Register request) {
        String email = normalizeEmail(request.email());
        validateNewPassword(request.password());
        if (users.findByEmail(email).isPresent()) throw new AuthException(409, "Email already registered");
        // Never automatically claim an existing offline customer profile.
        Customer customer = customers.create(new CustomerRequest(request.firstName(), request.lastName(),
                email, request.phone(), request.address(), true));
        return AuthDtos.Account.from(saveAccount(new UserAccount(email, passwords.encode(request.password()),
                UserRole.CUSTOMER, customer)));
    }

    @Transactional
    public AuthDtos.Token login(AuthDtos.Login request) {
        if (!validPasswordBytes(request.password())) throw new AuthException(401, "Invalid credentials");
        var account = users.findByEmailForUpdate(normalizeEmail(request.email())).orElse(null);
        boolean matches = passwords.matches(request.password(), account == null ? dummyHash : account.getPasswordHash());
        if (!matches || account == null || !account.isActive()
                || (account.getCustomer() != null && !account.getCustomer().isActive()))
            throw new AuthException(401, "Invalid credentials");
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiry = now.plus(30, ChronoUnit.MINUTES);
        String id = UUID.randomUUID().toString();
        sessions.deleteExpired(account.getId(), now);
        sessions.save(new LoginSession(id, account, expiry));
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(SecurityConfig.ISSUER)
                .audience(List.of(SecurityConfig.AUDIENCE)).subject(account.getId().toString())
                .id(id).issuedAt(now).expiresAt(expiry).claim("role", account.getRole().name()).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new AuthDtos.Token(token, "Bearer", expiry, AuthDtos.Account.from(account));
    }

    @Transactional(readOnly = true)
    public AuthDtos.Me me(Long id) {
        UserAccount user = get(id);
        return new AuthDtos.Me(AuthDtos.Account.from(user), AuthDtos.Profile.from(user.getCustomer()));
    }

    @Transactional
    public AuthDtos.Me updateProfile(Long id, AuthDtos.ProfileUpdate request) {
        UserAccount user = lock(id);
        if (user.getRole() != UserRole.CUSTOMER || user.getCustomer() == null)
            throw new AuthException(403, "Customer profile required");
        Customer customer = customerRepository.findByIdForUpdate(user.getCustomer().getId())
                .orElseThrow(() -> new AuthException(404, "Customer profile not found"));
        if (!user.isActive() || !customer.isActive()) throw new AuthException(403, "Account inactive");
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setPhone(optionalText(request.phone()));
        customer.setAddress(optionalText(request.address()));
        customerRepository.saveAndFlush(customer);
        return new AuthDtos.Me(AuthDtos.Account.from(user), AuthDtos.Profile.from(customer));
    }

    @Transactional
    public void logout(Long id, String sessionId) {
        lock(id);
        sessions.revoke(sessionId, id);
    }

    @Transactional
    public void changePassword(Long id, AuthDtos.ChangePassword request) {
        validateNewPassword(request.newPassword());
        UserAccount user = lock(id);
        if (!validPasswordBytes(request.currentPassword()) || !passwords.matches(request.currentPassword(), user.getPasswordHash()))
            throw new AuthException(400, "Current password is incorrect");
        user.setPasswordHash(passwords.encode(request.newPassword()));
        users.saveAndFlush(user);
        sessions.revokeAll(id);
    }

    @Transactional
    public AuthDtos.Account createManager(AuthDtos.CreateManager request) {
        validateNewPassword(request.password());
        return AuthDtos.Account.from(saveAccount(new UserAccount(normalizeEmail(request.email()),
                passwords.encode(request.password()), UserRole.MANAGER, null)));
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.Account> employees() {
        return users.findByRoleNotOrderByIdAsc(UserRole.CUSTOMER).stream().map(AuthDtos.Account::from).toList();
    }

    @Transactional
    public AuthDtos.Account setManagerActive(Long id, boolean active) {
        UserAccount user = lock(id);
        if (user.getRole() != UserRole.MANAGER) throw new AuthException(400, "Only manager status can be changed here");
        user.setActive(active);
        users.saveAndFlush(user);
        if (!active) sessions.revokeAll(id);
        return AuthDtos.Account.from(user);
    }

    @Transactional
    public void bootstrapAdmin(String email, String password) {
        if (users.existsByRole(UserRole.ADMIN)) return;
        if (email.isBlank() || password.isBlank())
            throw new IllegalStateException("Set STOCKFLOW_ADMIN_EMAIL and STOCKFLOW_ADMIN_PASSWORD for first startup");
        validateNewPassword(password);
        String normalized = normalizeEmail(email);
        if (normalized.length() > 254 || !normalized.matches("[^\\s@]+@[^\\s@]+"))
            throw new IllegalStateException("Invalid bootstrap administrator email");
        saveAccount(new UserAccount(normalized, passwords.encode(password), UserRole.ADMIN, null));
    }

    private UserAccount saveAccount(UserAccount user) {
        try { return users.saveAndFlush(user); }
        catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException v
                        && "uk_user_accounts_email_ci".equalsIgnoreCase(v.getConstraintName()))
                    throw new AuthException(409, "Email already registered");
            }
            throw ex;
        }
    }
    private UserAccount get(Long id) {
        return users.findById(id).orElseThrow(() -> new AuthException(401, "Account unavailable"));
    }
    private UserAccount lock(Long id) {
        return users.findByIdForUpdate(id).orElseThrow(() -> new AuthException(401, "Account unavailable"));
    }
    private String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }
    private String optionalText(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private boolean validPasswordBytes(String password) {
        return password != null && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
    private void validateNewPassword(String password) {
        if (password == null || password.isBlank() || password.length() < 12 || !validPasswordBytes(password))
            throw new AuthException(400, "Password must be at least 12 characters and at most 72 UTF-8 bytes");
    }
}
