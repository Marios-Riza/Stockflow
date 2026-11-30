package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.PagedResponse;
import com.stockflow.dto.SalesOrderRequest;
import com.stockflow.dto.SalesOrderResponse;
import com.stockflow.dto.SalesOrderStatusRequest;
import com.stockflow.model.SalesOrderStatus;
import com.stockflow.service.SalesOrderService;
import jakarta.validation.Valid;
import java.net.URI;
import com.stockflow.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Sales orders", description = "Customer orders and inventory reservations.")
@RestController
@RequestMapping("/api/orders")
public class SalesOrderController {
    private final SalesOrderService service;

    private final CurrentUser currentUser;
    public SalesOrderController(SalesOrderService service, CurrentUser currentUser) { this.service = service; this.currentUser = currentUser; }

    @GetMapping
    @Operation(summary = "List sales orders", description = "Staff see all; customers see only their own", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public PagedResponse<SalesOrderResponse> getAll(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "customerId", required = false) Long customerId,
            @RequestParam(name = "status", required = false) SalesOrderStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        Long owner = currentUser.customerId(jwt);
        if (owner != null && customerId != null) currentUser.requireOwner(owner, customerId);
        return service.getAll(owner == null ? customerId : owner, status, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get sales order", description = "Staff or owning customer", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public SalesOrderResponse getById(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        Long owner = currentUser.customerId(jwt);
        SalesOrderResponse order = service.getById(id);
        currentUser.requireOwner(owner, order.customerId());
        return order;
    }

    @PostMapping
    @Operation(summary = "Create or retry sales order", description = "Staff or owning customer; optional UUID Idempotency-Key; matching retry returns existing order", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "201", description = "Created or existing keyed result (where supported)", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    @ApiResponse(responseCode = "409", description = "Insufficient stock, inactive customer, archived product or key conflict", content = @Content)
    public ResponseEntity<SalesOrderResponse> create(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalesOrderRequest request,
            @RequestHeader(name = "Idempotency-Key", required = false) String key) {
        currentUser.requireOwner(currentUser.customerId(jwt), request.customerId());
        if (key != null) {
            try {
                String canonical = java.util.UUID.fromString(key).toString();
                if (!canonical.equalsIgnoreCase(key)) throw new IllegalArgumentException();
                key = canonical;
            } catch (IllegalArgumentException ex) {
                throw new com.stockflow.exception.SalesOrderException(400, "Idempotency-Key must be a UUID");
            }
        }
        SalesOrderResponse order = service.create(request, Long.valueOf(jwt.getSubject()), key);
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel sales order", description = "Staff or owning customer; eligible cancellations restore stock once", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public SalesOrderResponse cancel(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        Long owner = currentUser.customerId(jwt);
        currentUser.requireOwner(owner, service.getById(id).customerId());
        return service.updateStatus(id, SalesOrderStatus.CANCELLED);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change sales order status", description = "ADMIN or MANAGER; valid transitions only", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public SalesOrderResponse updateStatus(@PathVariable("id") Long id,
                                          @Valid @RequestBody SalesOrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
