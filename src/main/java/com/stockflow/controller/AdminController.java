package com.stockflow.controller;

import com.stockflow.dto.AuthDtos;
import com.stockflow.service.AuthService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AuthService service;
    public AdminController(AuthService service) { this.service = service; }

    @GetMapping("/employees")
    public List<AuthDtos.Account> employees() { return service.employees(); }

    @PostMapping("/managers")
    public ResponseEntity<AuthDtos.Account> createManager(@Valid @RequestBody AuthDtos.CreateManager request) {
        return ResponseEntity.status(201).body(service.createManager(request));
    }

    @PatchMapping("/managers/{id}/active")
    public AuthDtos.Account setActive(@PathVariable("id") Long id, @Valid @RequestBody AuthDtos.Active request) {
        return service.setManagerActive(id, request.active());
    }
}
