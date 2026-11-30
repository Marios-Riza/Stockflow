package com.stockflow.controller;

import com.stockflow.dto.PagedResponse;
import com.stockflow.model.StockMovement;
import com.stockflow.model.StockMovementType;
import com.stockflow.service.StockMovementService;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {
    private final StockMovementService service;

    public StockMovementController(StockMovementService service) { this.service = service; }

    @GetMapping
    public PagedResponse<com.stockflow.dto.StockMovementResponse> getAll(
            @RequestParam(name = "productId", required = false) Long productId,
            @RequestParam(name = "type", required = false) StockMovementType type,
            @RequestParam(name = "orderId", required = false) Long orderId,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size) {
        return service.getAll(productId, type, orderId, from, to, page, size);
    }
}
