package com.flash_sale.order_catalog_api.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PatchProductRequest(
        String name,
        BigDecimal price,
        Integer stock,
        Instant saleStartTime
) {
}
