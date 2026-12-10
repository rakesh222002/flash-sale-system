package com.flash_sale.order_catalog_api.dto;

import com.flash_sale.order_catalog_api.util.OutboxEventStatus;

import java.time.Instant;
import java.util.Map;

public record CreateOutboxEventRequest(
        String aggregateType,
        String aggregateId,
        String eventType,
        Map<String, Object> payload,
        OutboxEventStatus status,
        Integer retryCount,
        String lastError,
        Instant publishedAt
) {
}
