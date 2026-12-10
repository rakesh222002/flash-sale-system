package com.flash_sale.order_catalog_api.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CreateProductRequest(
        String name,
        Integer stock,
        BigDecimal price,
        Instant saleStartTime
) {
}
