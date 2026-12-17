package com.flash_sale.order_catalog_api.dto;

import java.util.UUID;

public record OrderStatusResponse(UUID orderId, String status) {
}
