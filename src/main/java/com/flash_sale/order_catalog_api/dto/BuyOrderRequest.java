package com.flash_sale.order_catalog_api.dto;

import java.util.UUID;

public record BuyOrderRequest(String userId, UUID productId) {
}
