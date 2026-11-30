package com.stockflow.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ProductRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9_-]{0,49}",
                message = "SKU must be 1-50 letters, digits, underscores or hyphens, starting with a letter or digit") String sku,
        @NotBlank @Size(max = 255) String name,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull @PositiveOrZero Integer quantity,
        @Size(max = 1000) String description,
        @PositiveOrZero Integer lowStockThreshold,
        @jakarta.validation.constraints.Positive Long categoryId,
        @PositiveOrZero Long version
) {
}
