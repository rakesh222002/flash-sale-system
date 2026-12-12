package com.flash_sale.order_catalog_api.dto;

import java.util.UUID;

public record BuyOrderResponse(
        UUID orderId,
        String userId,
        UUID productId,
        String status
) {
}
