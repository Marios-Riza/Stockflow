package com.stockflow.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.Parameter;
import com.stockflow.dto.CategoryRequest;
import com.stockflow.model.Category;
import com.stockflow.service.CategoryService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@io.swagger.v3.oas.annotations.tags.Tag(name = "Categories", description = "Product category management.")
@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryService service;
    public CategoryController(CategoryService service) { this.service = service; }
    @GetMapping
    @Operation(summary = "List categories", description = "Public")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public List<Category> getCategories() { return service.getCategories(); }
    @GetMapping("/{id}")
    @Operation(summary = "Get category", description = "Public")
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    public Category getCategory(@PathVariable("id") Long id) { return service.getCategory(id); }
    @PostMapping
    @Operation(summary = "Create category", description = "ADMIN or MANAGER", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Category> createCategory(@Valid @RequestBody CategoryRequest request) {
        Category category = service.createCategory(request);
        return ResponseEntity.created(URI.create("/api/categories/" + category.getId())).body(category);
    }
    @PutMapping("/{id}")
    @Operation(summary = "Update category", description = "ADMIN or MANAGER", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Success", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public Category updateCategory(@PathVariable("id") Long id, @Valid @RequestBody CategoryRequest request) {
        return service.updateCategory(id, request);
    }
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete unused category", description = "ADMIN or MANAGER; assigned categories cannot be deleted", security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "204", description = "No content", content = @Content)
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Access denied", content = @Content)
    public ResponseEntity<Void> deleteCategory(@PathVariable("id") Long id) {
        service.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}
