package com.stockflow.controller;

import com.stockflow.dto.SupplierRequest;
import com.stockflow.dto.PagedResponse;
import com.stockflow.model.Supplier;
import com.stockflow.service.SupplierService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {
    private final SupplierService service;

    public SupplierController(SupplierService service) {
        this.service = service;
    }

    @GetMapping
    public List<Supplier> getAll() { return service.getAll(); }

    @GetMapping("/{id}")
    public Supplier getById(@PathVariable("id") Long id) { return service.getById(id); }

    @GetMapping("/search")
    public PagedResponse<Supplier> search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id") String sort,
            @RequestParam(name = "direction", defaultValue = "asc") String direction) {
        return service.search(q, active, page, size, sort, direction);
    }

    @PostMapping
    public ResponseEntity<Supplier> create(@Valid @RequestBody SupplierRequest request) {
        Supplier entity = service.create(request);
        return ResponseEntity.created(URI.create("/api/suppliers/" + entity.getId())).body(entity);
    }

    @PutMapping("/{id}")
    public Supplier update(@PathVariable("id") Long id, @Valid @RequestBody SupplierRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable("id") Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
