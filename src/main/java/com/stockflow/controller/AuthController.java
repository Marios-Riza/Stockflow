package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.AuthDtos;
import com.stockflow.service.AuthService;
import com.stockflow.security.AuthRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Authentication", description = "Account registration, authentication and profiles.")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    private final AuthRateLimiter limiter;
    public AuthController(AuthService service, AuthRateLimiter limiter) { this.service = service; this.limiter = limiter; }

    @PostMapping("/register")
    @Operation(summary = "Register a customer", description = "Public; rate limited")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "429", description = "Too many requests", content = @Content)
    public ResponseEntity<AuthDtos.Account> register(@Valid @RequestBody AuthDtos.Register request, HttpServletRequest http) {
        limiter.checkRegister(http.getRemoteAddr());
        return ResponseEntity.status(201).body(service.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in and obtain access token", description = "Public; rate limited")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @Content)
    @ApiResponse(responseCode = "429", description = "Too many requests", content = @Content)
    public ResponseEntity<AuthDtos.Token> login(@Valid @RequestBody AuthDtos.Login request, HttpServletRequest http) {
        limiter.checkLogin(http.getRemoteAddr(), request.email());
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(service.login(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current account and profile", description = "Authenticated", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public AuthDtos.Me me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.me(Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/me/profile")
    @Operation(summary = "Update own customer profile", description = "CUSTOMER only", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public AuthDtos.Me updateProfile(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthDtos.ProfileUpdate request) {
        return service.updateProfile(Long.valueOf(jwt.getSubject()), request);
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke current session", description = "Authenticated", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Void> logout(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        service.logout(Long.valueOf(jwt.getSubject()), jwt.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password and revoke sessions", description = "Authenticated", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Void> changePassword(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthDtos.ChangePassword request) {
        service.changePassword(Long.valueOf(jwt.getSubject()), request);
        return ResponseEntity.noContent().build();
    }
}
