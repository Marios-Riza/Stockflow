package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.PagedResponse;
import com.stockflow.model.StockMovement;
import com.stockflow.model.StockMovementType;
import com.stockflow.service.StockMovementService;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Stock movements", description = "Read-only inventory audit trail.")
@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {
    private final StockMovementService service;

    public StockMovementController(StockMovementService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "List stock movements", description = "ADMIN or MANAGER; filter by product, type, order and date", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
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
