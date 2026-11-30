package com.stockflow.service;

import com.stockflow.dto.PagedResponse;
import com.stockflow.dto.PurchaseOrderRequest;
import com.stockflow.dto.PurchaseOrderResponse;
import com.stockflow.exception.SupplierException;
import com.stockflow.exception.InvalidSearchException;
import com.stockflow.exception.ProductNotFoundException;
import com.stockflow.exception.PurchaseOrderException;
import com.stockflow.model.*;
import com.stockflow.repository.SupplierRepository;
import com.stockflow.repository.ProductRepository;
import com.stockflow.repository.PurchaseOrderRepository;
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
public class PurchaseOrderService {
    private final PurchaseOrderRepository orders;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final StockMovementService stockMovements;

    public PurchaseOrderService(PurchaseOrderRepository orders, SupplierRepository suppliers, ProductRepository products,
                             StockMovementService stockMovements) {
        this.orders = orders;
        this.suppliers = suppliers;
        this.products = products;
        this.stockMovements = stockMovements;
    }

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request) {
        Supplier supplier = suppliers.findByIdForUpdate(request.supplierId())
                .orElseThrow(() -> new SupplierException(404, "Supplier not found: " + request.supplierId()));
        if (!supplier.isActive()) {
            throw new PurchaseOrderException(409, "Supplier is inactive");
        }

        // Stable product ordering keeps lock acquisition consistent across inventory operations.
        Map<Long, PurchaseOrderRequest.Item> items = new TreeMap<>();
        for (PurchaseOrderRequest.Item item : request.items()) {
            if (items.putIfAbsent(item.productId(), item) != null) {
                throw new PurchaseOrderException(400, "Duplicate product in order: " + item.productId());
            }
        }

        PurchaseOrder order = new PurchaseOrder(supplier);
        for (var entry : items.entrySet()) {
            Product product = lockProduct(entry.getKey());
            if (product.isArchived()) {
                throw new PurchaseOrderException(409, "Product is archived: " + product.getSku());
            }
            PurchaseOrderRequest.Item item = entry.getValue();
            order.addItem(product, item.quantity(), item.unitCost().setScale(2));
        }
        // Creating a purchase order does not change stock.
        return PurchaseOrderResponse.from(orders.saveAndFlush(order));
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse getById(Long id) {
        return PurchaseOrderResponse.from(orders.findById(id)
                .orElseThrow(() -> new PurchaseOrderException(404, "Purchase order not found: " + id)));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PurchaseOrderResponse> getAll(Long supplierId, PurchaseOrderStatus status, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (supplierId != null && supplierId <= 0)) {
            throw new InvalidSearchException("Invalid supplier ID, page or page size (1-100)");
        }
        Specification<PurchaseOrder> spec = (root, query, cb) -> {
            var filters = new ArrayList<Predicate>();
            if (supplierId != null) filters.add(cb.equal(root.get("supplier").get("id"), supplierId));
            if (status != null) filters.add(cb.equal(root.get("status"), status));
            return cb.and(filters.toArray(Predicate[]::new));
        };
        var result = orders.findAll(spec, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return new PagedResponse<>(result.getContent().stream().map(PurchaseOrderResponse::from).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public PurchaseOrderResponse updateStatus(Long id, PurchaseOrderStatus next) {
        PurchaseOrder order = orders.findByIdForUpdate(id)
                .orElseThrow(() -> new PurchaseOrderException(404, "Purchase order not found: " + id));
        PurchaseOrderStatus current = order.getStatus();
        // Retrying receipt must not add inventory twice.
        if (current == next) return PurchaseOrderResponse.from(order);

        boolean allowed = switch (current) {
            case PENDING -> next == PurchaseOrderStatus.ORDERED || next == PurchaseOrderStatus.CANCELLED;
            case ORDERED -> next == PurchaseOrderStatus.RECEIVED || next == PurchaseOrderStatus.CANCELLED;
            case RECEIVED, CANCELLED -> false;
        };
        if (!allowed) {
            throw new PurchaseOrderException(409, "Cannot change purchase order status from " + current + " to " + next);
        }

        if (next == PurchaseOrderStatus.RECEIVED) {
            Map<Long, Integer> quantities = new TreeMap<>();
            for (PurchaseOrderItem item : order.getItems()) {
                quantities.put(item.getProductId(), item.getQuantity());
            }
            for (var entry : quantities.entrySet()) {
                Product product = lockProduct(entry.getKey());
                int previousQuantity = product.getQuantity();
                try {
                    product.setQuantity(Math.addExact(previousQuantity, entry.getValue()));
                } catch (ArithmeticException ex) {
                    throw new PurchaseOrderException(409, "Receiving stock would exceed the inventory limit for " + product.getSku());
                }
                stockMovements.record(product, StockMovementType.PURCHASE_RECEIVED,
                        previousQuantity, product.getQuantity(), order.getId());
            }
            order.markReceived();
        } else {
            order.setStatus(next);
        }
        return PurchaseOrderResponse.from(orders.saveAndFlush(order));
    }

    private Product lockProduct(Long id) {
        return products.findByIdForUpdate(id).orElseThrow(() -> new ProductNotFoundException(id));
    }
}
