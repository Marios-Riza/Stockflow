package com.stockflow.controller;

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

@RestController
@RequestMapping("/api/orders")
public class SalesOrderController {
    private final SalesOrderService service;

    private final CurrentUser currentUser;
    public SalesOrderController(SalesOrderService service, CurrentUser currentUser) { this.service = service; this.currentUser = currentUser; }

    @GetMapping
    public PagedResponse<SalesOrderResponse> getAll(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(name = "customerId", required = false) Long customerId,
            @RequestParam(name = "status", required = false) SalesOrderStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        Long owner = currentUser.customerId(jwt);
        if (owner != null && customerId != null) currentUser.requireOwner(owner, customerId);
        return service.getAll(owner == null ? customerId : owner, status, page, size);
    }

    @GetMapping("/{id}")
    public SalesOrderResponse getById(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        Long owner = currentUser.customerId(jwt);
        SalesOrderResponse order = service.getById(id);
        currentUser.requireOwner(owner, order.customerId());
        return order;
    }

    @PostMapping
    public ResponseEntity<SalesOrderResponse> create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SalesOrderRequest request,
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
    public SalesOrderResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        Long owner = currentUser.customerId(jwt);
        currentUser.requireOwner(owner, service.getById(id).customerId());
        return service.updateStatus(id, SalesOrderStatus.CANCELLED);
    }

    @PatchMapping("/{id}/status")
    public SalesOrderResponse updateStatus(@PathVariable("id") Long id,
                                          @Valid @RequestBody SalesOrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
