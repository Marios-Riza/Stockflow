package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.AuthDtos;
import com.stockflow.service.AuthService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Employees", description = "Administrator only.")
@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AuthService service;
    public AdminController(AuthService service) { this.service = service; }

    @GetMapping("/employees")
    @Operation(summary = "List employee accounts", description = "ADMIN", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public List<AuthDtos.Account> employees() { return service.employees(); }

    @PostMapping("/managers")
    @Operation(summary = "Create manager account", description = "ADMIN", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<AuthDtos.Account> createManager(@Valid @RequestBody AuthDtos.CreateManager request) {
        return ResponseEntity.status(201).body(service.createManager(request));
    }

    @PatchMapping("/managers/{id}/active")
    @Operation(summary = "Activate or deactivate manager", description = "ADMIN; disabling revokes sessions", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public AuthDtos.Account setActive(@PathVariable("id") Long id, @Valid @RequestBody AuthDtos.Active request) {
        return service.setManagerActive(id, request.active());
    }
}
