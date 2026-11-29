package com.stockflow.service;

import com.stockflow.dto.SupplierRequest;
import com.stockflow.dto.PagedResponse;
import com.stockflow.exception.SupplierException;
import com.stockflow.exception.InvalidSearchException;
import com.stockflow.model.Supplier;
import com.stockflow.repository.SupplierRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SupplierService {
    private final SupplierRepository repository;

    public SupplierService(SupplierRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Supplier> getAll() {
        return repository.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Supplier getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new SupplierException(404, "Supplier not found: " + id));
    }

    private Supplier getByIdForUpdate(Long id) {
        return repository.findByIdForUpdate(id)
                .orElseThrow(() -> new SupplierException(404, "Supplier not found: " + id));
    }

    @Transactional
    public Supplier create(SupplierRequest request) {
        Supplier entity = new Supplier();
        apply(entity, request);
        return save(entity);
    }

    @Transactional
    public Supplier update(Long id, SupplierRequest request) {
        Supplier entity = getByIdForUpdate(id);
        apply(entity, request);
        return save(entity);
    }

    @Transactional
    public void deactivate(Long id) {
        Supplier entity = getByIdForUpdate(id);
        entity.setActive(false);
        repository.saveAndFlush(entity);
    }

    private void apply(Supplier entity, SupplierRequest request) {
        entity.setCompanyName(request.companyName().trim());
        entity.setContactPerson(optionalText(request.contactPerson()));
        entity.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        entity.setPhone(optionalText(request.phone()));
        entity.setAddress(optionalText(request.address()));
        if (request.active() != null) entity.setActive(request.active());
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Supplier save(Supplier entity) {
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && "uk_suppliers_email_ci".equalsIgnoreCase(violation.getConstraintName())) {
                    throw new SupplierException(409, "Supplier email already exists");
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<Supplier> search(String q, Boolean active, int page, int size,
                                     String sort, String direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidSearchException("Page must be nonnegative and size must be between 1 and 100");
        }
        if (!Set.of("id", "companyName", "contactPerson", "email", "active", "createdAt", "updatedAt").contains(sort)) {
            throw new InvalidSearchException("Unsupported sort field");
        }
        if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction)) {
            throw new InvalidSearchException("Direction must be asc or desc");
        }
        if (q != null && q.length() > 200) {
            throw new InvalidSearchException("Search text must be at most 200 characters");
        }

        Specification<Supplier> spec = (root, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String term = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                filters.add(cb.or(
                        cb.like(cb.lower(root.<String>get("companyName")), term, '!'),
                        cb.like(cb.lower(root.<String>get("contactPerson")), term, '!'),
                        cb.like(cb.lower(root.<String>get("email")), term, '!'),
                        cb.like(cb.lower(root.<String>get("phone")), term, '!')
                ));
            }
            if (active != null) filters.add(cb.equal(root.get("active"), active));
            return cb.and(filters.toArray(Predicate[]::new));
        };
        Sort ordering = Sort.by(Sort.Direction.fromString(direction), sort);
        if (!"id".equals(sort)) ordering = ordering.and(Sort.by("id"));
        var result = repository.findAll(spec, PageRequest.of(page, size, ordering));
        return new PagedResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
