package com.flash_sale.order_catalog_api.dto;

import com.flash_sale.order_catalog_api.model.Product;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String name,
        Integer stock,
        BigDecimal price,
        Instant createdAt,
        Instant saleStartTime
) {
    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getStock(),
                product.getPrice(),
                product.getCreatedAt(),
                product.getSaleStartTime()
        );
    }
}
