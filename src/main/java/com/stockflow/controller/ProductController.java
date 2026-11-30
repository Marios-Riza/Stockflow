package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.ProductRequest;
import com.stockflow.model.Product;
import com.stockflow.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PatchMapping;
import java.net.URI;
import java.math.BigDecimal;
import com.stockflow.dto.ProductPage;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Products", description = "Public catalog and staff inventory management.")
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "List active products", description = "Public; excludes archived products")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public List<Product> getProducts() {
        return productService.getProducts();
    }

    @GetMapping("/search")
    @Operation(summary = "Search active catalog", description = "Public; excludes archived products")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public ProductPage search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "lowStock", required = false) Boolean lowStock,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id") String sort,
            @RequestParam(name = "direction", defaultValue = "asc") String direction) {
        return productService.search(q, categoryId, minPrice, maxPrice, lowStock, false, page, size, sort, direction);
    }

    @GetMapping("/manage/search")
    @Operation(summary = "Search inventory including archived products", description = "ADMIN or MANAGER", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ProductPage manageSearch(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "categoryId", required = false) Long categoryId,
            @RequestParam(name = "minPrice", required = false) BigDecimal minPrice,
            @RequestParam(name = "maxPrice", required = false) BigDecimal maxPrice,
            @RequestParam(name = "lowStock", required = false) Boolean lowStock,
            @RequestParam(name = "archived", required = false) Boolean archived,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id") String sort,
            @RequestParam(name = "direction", defaultValue = "asc") String direction) {
        return productService.search(q, categoryId, minPrice, maxPrice, lowStock, archived, page, size, sort, direction);
    }

    public record ArchiveRequest(@NotNull Boolean archived) {}

    @PatchMapping("/{id}/archive")
    @Operation(summary = "Archive or restore product", description = "ADMIN or MANAGER; stock and history unchanged", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public Product archive(@PathVariable("id") Long id, @Valid @RequestBody ArchiveRequest request) {
        return productService.setArchived(id, request.archived());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get active product", description = "Public; archived products return 404")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public Product getProduct(@PathVariable("id") Long id) {
        return productService.getProduct(id);
    }

    @PostMapping
    @Operation(summary = "Create product", description = "ADMIN or MANAGER", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Product> createProduct(@Valid @RequestBody ProductRequest request) {
        Product product = productService.createProduct(request);
        URI location = URI.create("/api/products/" + product.getId());
        return ResponseEntity.created(location).body(product);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update product with version check", description = "ADMIN or MANAGER; send current version; stale version returns 409, missing version returns 428", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    @ApiResponse(responseCode = "409", description = "Stale version or duplicate SKU", content = @Content)
    @ApiResponse(responseCode = "428", description = "Product version required", content = @Content)
    public Product updateProduct(@PathVariable("id") Long id,
                                 @Valid @RequestBody ProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete unused product", description = "ADMIN or MANAGER; order history prevents deletion", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Void> deleteProduct(@PathVariable("id") Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
