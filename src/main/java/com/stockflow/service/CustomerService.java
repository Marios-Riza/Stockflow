package com.stockflow.service;

import com.stockflow.dto.CustomerRequest;
import com.stockflow.dto.PagedResponse;
import com.stockflow.exception.CustomerException;
import com.stockflow.exception.InvalidSearchException;
import com.stockflow.model.Customer;
import com.stockflow.repository.CustomerRepository;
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
public class CustomerService {
    private final CustomerRepository repository;
    private final com.stockflow.repository.UserAccountRepository users;

    public CustomerService(CustomerRepository repository, com.stockflow.repository.UserAccountRepository users) {
        this.repository = repository;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<Customer> getAll() {
        return repository.findAll(Sort.by("id"));
    }

    @Transactional(readOnly = true)
    public Customer getById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new CustomerException(404, "Customer not found: " + id));
    }

    private Customer getByIdForUpdate(Long id) {
        return repository.findByIdForUpdate(id)
                .orElseThrow(() -> new CustomerException(404, "Customer not found: " + id));
    }

    @Transactional
    public Customer create(CustomerRequest request) {
        Customer entity = new Customer();
        apply(entity, request);
        return save(entity);
    }

    @Transactional
    public Customer update(Long id, CustomerRequest request) {
        Customer entity = getByIdForUpdate(id);
        if (users.existsByCustomer_Id(id) && !entity.getEmail().equalsIgnoreCase(request.email().trim())) {
            throw new CustomerException(409, "Cannot change the email of a linked customer account");
        }
        apply(entity, request);
        return save(entity);
    }

    @Transactional
    public void deactivate(Long id) {
        Customer entity = getByIdForUpdate(id);
        entity.setActive(false);
        repository.saveAndFlush(entity);
    }

    private void apply(Customer entity, CustomerRequest request) {
        entity.setFirstName(request.firstName().trim());
        entity.setLastName(request.lastName().trim());
        entity.setEmail(request.email().trim().toLowerCase(Locale.ROOT));
        entity.setPhone(optionalText(request.phone()));
        entity.setAddress(optionalText(request.address()));
        if (request.active() != null) entity.setActive(request.active());
    }

    private String optionalText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Customer save(Customer entity) {
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                        && "uk_customers_email_ci".equalsIgnoreCase(violation.getConstraintName())) {
                    throw new CustomerException(409, "Customer email already exists");
                }
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<Customer> search(String q, Boolean active, int page, int size,
                                     String sort, String direction) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidSearchException("Page must be nonnegative and size must be between 1 and 100");
        }
        if (!Set.of("id", "firstName", "lastName", "email", "active", "createdAt", "updatedAt").contains(sort)) {
            throw new InvalidSearchException("Unsupported sort field");
        }
        if (!"asc".equalsIgnoreCase(direction) && !"desc".equalsIgnoreCase(direction)) {
            throw new InvalidSearchException("Direction must be asc or desc");
        }
        if (q != null && q.length() > 200) {
            throw new InvalidSearchException("Search text must be at most 200 characters");
        }

        Specification<Customer> spec = (root, query, cb) -> {
            List<Predicate> filters = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String term = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                filters.add(cb.or(
                        cb.like(cb.lower(root.<String>get("firstName")), term, '!'),
                        cb.like(cb.lower(root.<String>get("lastName")), term, '!'),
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
