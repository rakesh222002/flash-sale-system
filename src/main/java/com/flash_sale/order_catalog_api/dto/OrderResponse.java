package com.flash_sale.order_catalog_api.dto;

import com.flash_sale.order_catalog_api.model.Order;

import java.time.Instant;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        String userId,
        UUID productId,
        String status,
        String checkoutUrl,
        Instant createdAt,
        Instant updatedAt
) {
    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getProductId(),
                order.getStatus(),
                order.getCheckoutUrl(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
