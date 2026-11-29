package com.stockflow.controller;

import com.stockflow.dto.PagedResponse;
import com.stockflow.dto.SalesOrderRequest;
import com.stockflow.dto.SalesOrderResponse;
import com.stockflow.dto.SalesOrderStatusRequest;
import com.stockflow.model.SalesOrderStatus;
import com.stockflow.service.SalesOrderService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
public class SalesOrderController {
    private final SalesOrderService service;

    public SalesOrderController(SalesOrderService service) { this.service = service; }

    @GetMapping
    public PagedResponse<SalesOrderResponse> getAll(
            @RequestParam(name = "customerId", required = false) Long customerId,
            @RequestParam(name = "status", required = false) SalesOrderStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return service.getAll(customerId, status, page, size);
    }

    @GetMapping("/{id}")
    public SalesOrderResponse getById(@PathVariable("id") Long id) { return service.getById(id); }

    @PostMapping
    public ResponseEntity<SalesOrderResponse> create(@Valid @RequestBody SalesOrderRequest request) {
        SalesOrderResponse order = service.create(request);
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @PatchMapping("/{id}/status")
    public SalesOrderResponse updateStatus(@PathVariable("id") Long id,
                                          @Valid @RequestBody SalesOrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
