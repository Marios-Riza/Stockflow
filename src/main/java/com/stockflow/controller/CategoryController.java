package com.stockflow.controller;

import com.stockflow.dto.CategoryRequest;
import com.stockflow.model.Category;
import com.stockflow.service.CategoryService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryService service;
    public CategoryController(CategoryService service) { this.service = service; }
    @GetMapping
    public List<Category> getCategories() { return service.getCategories(); }
    @GetMapping("/{id}")
    public Category getCategory(@PathVariable("id") Long id) { return service.getCategory(id); }
    @PostMapping
    public ResponseEntity<Category> createCategory(@Valid @RequestBody CategoryRequest request) {
        Category category = service.createCategory(request);
        return ResponseEntity.created(URI.create("/api/categories/" + category.getId())).body(category);
    }
    @PutMapping("/{id}")
    public Category updateCategory(@PathVariable("id") Long id, @Valid @RequestBody CategoryRequest request) {
        return service.updateCategory(id, request);
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCategory(@PathVariable("id") Long id) {
        service.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}
