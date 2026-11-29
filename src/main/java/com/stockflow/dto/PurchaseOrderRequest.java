package com.stockflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.math.BigDecimal;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.PositiveOrZero;

public record PurchaseOrderRequest(
        @NotNull @Positive Long supplierId,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> items
) {
    public record Item(@NotNull @Positive Long productId, @NotNull @Positive Integer quantity,
                       @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal unitCost) {}
}
