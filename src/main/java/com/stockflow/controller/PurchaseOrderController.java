package com.stockflow.controller;

import com.stockflow.dto.PagedResponse;
import com.stockflow.dto.PurchaseOrderRequest;
import com.stockflow.dto.PurchaseOrderResponse;
import com.stockflow.dto.PurchaseOrderStatusRequest;
import com.stockflow.model.PurchaseOrderStatus;
import com.stockflow.service.PurchaseOrderService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {
    private final PurchaseOrderService service;

    public PurchaseOrderController(PurchaseOrderService service) { this.service = service; }

    @GetMapping
    public PagedResponse<PurchaseOrderResponse> getAll(
            @RequestParam(name = "supplierId", required = false) Long supplierId,
            @RequestParam(name = "status", required = false) PurchaseOrderStatus status,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return service.getAll(supplierId, status, page, size);
    }

    @GetMapping("/{id}")
    public PurchaseOrderResponse getById(@PathVariable("id") Long id) { return service.getById(id); }

    @PostMapping
    public ResponseEntity<PurchaseOrderResponse> create(@Valid @RequestBody PurchaseOrderRequest request) {
        PurchaseOrderResponse order = service.create(request);
        return ResponseEntity.created(URI.create("/api/purchase-orders/" + order.id())).body(order);
    }

    @PatchMapping("/{id}/status")
    public PurchaseOrderResponse updateStatus(@PathVariable("id") Long id,
                                          @Valid @RequestBody PurchaseOrderStatusRequest request) {
        return service.updateStatus(id, request.status());
    }
}
