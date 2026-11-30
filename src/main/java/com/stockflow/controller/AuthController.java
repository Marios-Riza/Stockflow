package com.stockflow.controller;

import com.stockflow.dto.AuthDtos;
import com.stockflow.service.AuthService;
import com.stockflow.security.AuthRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;
    private final AuthRateLimiter limiter;
    public AuthController(AuthService service, AuthRateLimiter limiter) { this.service = service; this.limiter = limiter; }

    @PostMapping("/register")
    public ResponseEntity<AuthDtos.Account> register(@Valid @RequestBody AuthDtos.Register request, HttpServletRequest http) {
        limiter.checkRegister(http.getRemoteAddr());
        return ResponseEntity.status(201).body(service.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthDtos.Token> login(@Valid @RequestBody AuthDtos.Login request, HttpServletRequest http) {
        limiter.checkLogin(http.getRemoteAddr(), request.email());
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(service.login(request));
    }

    @GetMapping("/me")
    public AuthDtos.Me me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(Long.valueOf(jwt.getSubject()));
    }

    @PutMapping("/me/profile")
    public AuthDtos.Me updateProfile(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthDtos.ProfileUpdate request) {
        return service.updateProfile(Long.valueOf(jwt.getSubject()), request);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal Jwt jwt) {
        service.logout(Long.valueOf(jwt.getSubject()), jwt.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AuthDtos.ChangePassword request) {
        service.changePassword(Long.valueOf(jwt.getSubject()), request);
        return ResponseEntity.noContent().build();
    }
}
