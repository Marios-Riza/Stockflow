package com.stockflow.service;

import com.stockflow.dto.PagedResponse;
import com.stockflow.exception.InvalidSearchException;
import com.stockflow.model.Product;
import com.stockflow.model.StockMovement;
import com.stockflow.model.StockMovementType;
import com.stockflow.repository.StockMovementRepository;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StockMovementService {
    private final StockMovementRepository repository;
    private final com.stockflow.repository.UserAccountRepository users;

    public StockMovementService(StockMovementRepository repository, com.stockflow.repository.UserAccountRepository users) {
        this.repository = repository;
        this.users = users;
    }

    // A movement must be saved in the same transaction as the inventory change.
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Product product, StockMovementType type, int before, int after, Long orderId) {
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        Long actorId = authentication != null && authentication.getPrincipal() instanceof org.springframework.security.oauth2.jwt.Jwt jwt
                ? Long.valueOf(jwt.getSubject()) : null;
        repository.save(new StockMovement(product, type, before, after, orderId, actorId));
    }

    @Transactional(readOnly = true)
    public PagedResponse<com.stockflow.dto.StockMovementResponse> getAll(Long productId, StockMovementType type,
                                               Long orderId, Instant from, Instant to, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (productId != null && productId <= 0)
                || (orderId != null && orderId <= 0) || (from != null && to != null && from.isAfter(to))) {
            throw new InvalidSearchException("Invalid movement filters or pagination");
        }
        Specification<StockMovement> spec = (root, query, cb) -> {
            var filters = new ArrayList<Predicate>();
            if (productId != null) filters.add(cb.equal(root.get("productId"), productId));
            if (type != null) filters.add(cb.equal(root.get("type"), type));
            if (orderId != null) filters.add(cb.equal(root.get("orderId"), orderId));
            if (from != null) filters.add(cb.greaterThanOrEqualTo(root.<Instant>get("createdAt"), from));
            if (to != null) filters.add(cb.lessThanOrEqualTo(root.<Instant>get("createdAt"), to));
            return cb.and(filters.toArray(Predicate[]::new));
        };
        var result = repository.findAll(spec, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        var ids = result.getContent().stream().map(StockMovement::getActorUserId).filter(java.util.Objects::nonNull).distinct().toList();
        var actors = new java.util.HashMap<Long, com.stockflow.dto.StockMovementResponse.Actor>();
        for (var user : users.findAllById(ids)) {
            var customer = user.getCustomer();
            String name = customer == null ? null : customer.getFirstName() + " " + customer.getLastName();
            actors.put(user.getId(), new com.stockflow.dto.StockMovementResponse.Actor(user.getId(), name, user.getEmail(), user.getRole()));
        }
        var content = result.getContent().stream().map(m -> com.stockflow.dto.StockMovementResponse.from(m, actors.get(m.getActorUserId()))).toList();
        return new PagedResponse<>(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
