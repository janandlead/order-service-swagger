package com.javacodeex.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record OrderRequest(
        @Schema(description = "Inventory product code", example = "P1004")
        @NotBlank String productCode,
        @Schema(description = "Requested quantity", example = "2")
        @NotNull @Positive Integer quantity,
        @Schema(description = "Order unit price", example = "75000")
        @NotNull @Positive BigDecimal price
) {
}
