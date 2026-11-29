package com.stockflow.dto;

import com.stockflow.model.Customer;
import com.stockflow.model.UserAccount;
import com.stockflow.model.UserRole;
import jakarta.validation.constraints.*;
import java.time.Instant;

public final class AuthDtos {
    private AuthDtos() {}
    public record Register(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @Size(max = 40) String phone,
            @Size(max = 500) String address) {}
    public record Login(@NotBlank @Email @Size(max = 254) String email,
                        @NotBlank @Size(max = 72) String password) {}
    public record CreateManager(@NotBlank @Email @Size(max = 254) String email,
                                @NotBlank @Size(min = 12, max = 72) String password) {}
    public record ChangePassword(@NotBlank @Size(max = 72) String currentPassword,
                                 @NotBlank @Size(min = 12, max = 72) String newPassword) {}
    public record ProfileUpdate(@NotBlank @Size(max = 100) String firstName,
                                @NotBlank @Size(max = 100) String lastName,
                                @Size(max = 40) String phone,
                                @Size(max = 500) String address) {}
    public record Active(@NotNull Boolean active) {}
    public record Account(Long id, String email, UserRole role, boolean active, Long customerId, Instant createdAt) {
        public static Account from(UserAccount user) {
            return new Account(user.getId(), user.getEmail(), user.getRole(), user.isActive(),
                    user.getCustomer() == null ? null : user.getCustomer().getId(), user.getCreatedAt());
        }
    }
    public record Profile(Long id, String firstName, String lastName, String email,
                          String phone, String address, boolean active) {
        public static Profile from(Customer customer) {
            return customer == null ? null : new Profile(customer.getId(), customer.getFirstName(),
                    customer.getLastName(), customer.getEmail(), customer.getPhone(), customer.getAddress(), customer.isActive());
        }
    }
    public record Me(Account account, Profile customer) {}
    public record Token(String accessToken, String tokenType, Instant expiresAt, Account account) {}
}
