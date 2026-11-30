package com.stockflow.service;

import com.stockflow.dto.PagedResponse;
import com.stockflow.dto.SalesOrderRequest;
import com.stockflow.dto.SalesOrderResponse;
import com.stockflow.exception.CustomerException;
import com.stockflow.exception.InvalidSearchException;
import com.stockflow.exception.ProductNotFoundException;
import com.stockflow.exception.SalesOrderException;
import com.stockflow.model.*;
import com.stockflow.repository.CustomerRepository;
import com.stockflow.repository.ProductRepository;
import com.stockflow.repository.SalesOrderRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesOrderService {
    private final SalesOrderRepository orders;
    private final CustomerRepository customers;
    private final ProductRepository products;
    private final StockMovementService stockMovements;

    public SalesOrderService(SalesOrderRepository orders, CustomerRepository customers, ProductRepository products,
                             StockMovementService stockMovements) {
        this.orders = orders;
        this.customers = customers;
        this.products = products;
        this.stockMovements = stockMovements;
    }

    @Transactional
    public SalesOrderResponse create(SalesOrderRequest request, Long actorId, String key) {
        Customer customer = customers.findByIdForUpdate(request.customerId())
                .orElseThrow(() -> new CustomerException(404, "Customer not found: " + request.customerId()));
        // Sort by product ID so competing orders take locks in the same order.
        Map<Long, Integer> quantities = new TreeMap<>();
        for (SalesOrderRequest.Item item : request.items()) {
            if (quantities.putIfAbsent(item.productId(), item.quantity()) != null) {
                throw new SalesOrderException(400, "Duplicate product in order: " + item.productId());
            }
        }

        // The customer row lock serializes retries for this customer. Check before stock validation.
        if (key != null) {
            var existing = orders.findByCustomer_IdAndRequestActorIdAndRequestKey(customer.getId(), actorId, key);
            if (existing.isPresent()) {
                Map<Long, Integer> original = new TreeMap<>();
                for (SalesOrderItem item : existing.get().getItems()) original.put(item.getProductId(), item.getQuantity());
                if (!original.equals(quantities))
                    throw new SalesOrderException(409, "Idempotency key was already used with different items");
                return SalesOrderResponse.from(existing.get());
            }
        }
        if (!customer.isActive()) throw new SalesOrderException(409, "Customer is inactive");
        SalesOrder order = new SalesOrder(customer);
        if (key != null) order.identifyRequest(actorId, key);
        Map<Long, Product> affectedProducts = new TreeMap<>();
        for (var entry : quantities.entrySet()) {
            Product product = lockProduct(entry.getKey());
            if (product.isArchived()) {
                throw new SalesOrderException(409, "Product is archived: " + product.getSku());
            }
            int quantity = entry.getValue();
            if (product.getQuantity() < quantity) {
                throw new SalesOrderException(409, "Insufficient stock for " + product.getSku()
                        + " (available: " + product.getQuantity() + ", requested: " + quantity + ")");
            }
            order.addItem(product, quantity);
            product.setQuantity(product.getQuantity() - quantity);
            affectedProducts.put(entry.getKey(), product);
        }
        // Save first to obtain the order ID for the audit entries; everything shares one transaction.
        SalesOrder saved = orders.saveAndFlush(order);
        for (var entry : affectedProducts.entrySet()) {
            Product product = entry.getValue();
            stockMovements.record(product, StockMovementType.SALE_RESERVED,
                    product.getQuantity() + quantities.get(entry.getKey()), product.getQuantity(), saved.getId());
        }
        return SalesOrderResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public SalesOrderResponse getById(Long id) {
        return SalesOrderResponse.from(orders.findById(id)
                .orElseThrow(() -> new SalesOrderException(404, "Sales order not found: " + id)));
    }

    @Transactional(readOnly = true)
    public PagedResponse<SalesOrderResponse> getAll(Long customerId, SalesOrderStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (customerId != null && customerId <= 0)) {
            throw new InvalidSearchException("Invalid customer ID, page or page size (1-100)");
        }
        Specification<SalesOrder> spec = (root, query, cb) -> {
            var filters = new ArrayList<Predicate>();
            if (customerId != null) filters.add(cb.equal(root.get("customer").get("id"), customerId));
            if (status != null) filters.add(cb.equal(root.get("status"), status));
            return cb.and(filters.toArray(Predicate[]::new));
        };
        var result = orders.findAll(spec, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return new PagedResponse<>(result.getContent().stream().map(SalesOrderResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public SalesOrderResponse updateStatus(Long id, SalesOrderStatus next) {
        SalesOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new SalesOrderException(404, "Sales order not found: " + id));
        SalesOrderStatus current = order.getStatus();
        // Retrying the same status must not restore stock twice.
        if (current == next) return SalesOrderResponse.from(order);

        boolean allowed = switch (current) {
            case PENDING -> next == SalesOrderStatus.CONFIRMED || next == SalesOrderStatus.CANCELLED;
            case CONFIRMED -> next == SalesOrderStatus.SHIPPED || next == SalesOrderStatus.CANCELLED;
            case SHIPPED -> next == SalesOrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new SalesOrderException(409, "Cannot change order status from " + current + " to " + next);
        }

        if (next == SalesOrderStatus.CANCELLED) {
            Map<Long, Integer> quantities = new TreeMap<>();
            for (SalesOrderItem item : order.getItems()) {
                quantities.put(item.getProductId(), item.getQuantity());
            }
            for (var entry : quantities.entrySet()) {
                Product product = lockProduct(entry.getKey());
                int previousQuantity = product.getQuantity();
                try {
                    product.setQuantity(Math.addExact(previousQuantity, entry.getValue()));
                } catch (ArithmeticException ex) {
                    throw new SalesOrderException(409, "Restoring stock would exceed the inventory limit for " + product.getSku());
                }
                stockMovements.record(product, StockMovementType.SALE_CANCELLED,
                        previousQuantity, product.getQuantity(), order.getId());
            }
        }
        order.setStatus(next);
        return SalesOrderResponse.from(orders.saveAndFlush(order));
    }

    private Product lockProduct(Long id) {
        return products.findByIdForUpdate(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
