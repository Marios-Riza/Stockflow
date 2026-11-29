package com.stockflow.controller;

import com.stockflow.dto.CustomerRequest;
import com.stockflow.dto.PagedResponse;
import com.stockflow.model.Customer;
import com.stockflow.service.CustomerService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    @GetMapping
    public List<Customer> getAll() { return service.getAll(); }

    @GetMapping("/{id}")
    public Customer getById(@PathVariable("id") Long id) { return service.getById(id); }

    @GetMapping("/search")
    public PagedResponse<Customer> search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "active", required = false) Boolean active,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "10") int size,
            @RequestParam(name = "sort", defaultValue = "id") String sort,
            @RequestParam(name = "direction", defaultValue = "asc") String direction) {
        return service.search(q, active, page, size, sort, direction);
    }

    @PostMapping
    public ResponseEntity<Customer> create(@Valid @RequestBody CustomerRequest request) {
        Customer entity = service.create(request);
        return ResponseEntity.created(URI.create("/api/customers/" + entity.getId())).body(entity);
    }

    @PutMapping("/{id}")
    public Customer update(@PathVariable("id") Long id, @Valid @RequestBody CustomerRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deactivate(@PathVariable("id") Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
