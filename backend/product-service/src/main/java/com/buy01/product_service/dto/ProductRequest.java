package com.buy01.product_service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record ProductRequest(
        @NotBlank(message = "Product name is required") @Size(max = 100, message = "Product name cannot be longer than 100 characters") String name,
        @NotBlank(message = "Description is required") @Size(max = 500, message = "Description cannot be longer than 500 characters") String description,
        @NotNull(message = "Price is required") @DecimalMin(value = "0.01", message = "Price must be greater than 0") BigDecimal price,
        @NotNull(message = "Stock quantity is required") @Min(value = 0, message = "Stock cannot be negative") Integer stockQuantity,
        @NotBlank(message = "Category is required") String category,
        @NotEmpty(message = "At least one image is required") @Size(max = 4, message = "A product can have at most 4 images") List<@NotBlank(message = "Invalid image") String> mediaIds) {
}