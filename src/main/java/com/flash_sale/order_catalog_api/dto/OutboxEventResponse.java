package com.flash_sale.order_catalog_api.dto;

import com.flash_sale.order_catalog_api.model.OutboxEvent;
import com.flash_sale.order_catalog_api.util.OutboxEventStatus;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

public record OutboxEventResponse(
        UUID id,
        String aggregateType,
        String aggregateId,
        String eventType,
        Map<String, Object> payload,
        OutboxEventStatus status,
        Integer retryCount,
        String lastError,
        Instant createdAt,
        Instant publishedAt
) {
    public static OutboxEventResponse from(OutboxEvent event) {
        Map<String, Object> safePayload = event.getPayload() != null
                ? Collections.unmodifiableMap(event.getPayload())
                : Map.of();
        return new OutboxEventResponse(
                event.getId(),
                event.getAggregateType(),
                event.getAggregateId(),
                event.getEventType(),
                safePayload,
                event.getStatus(),
                event.getRetryCount(),
                event.getLastError(),
                event.getCreatedAt(),
                event.getPublishedAt()
        );
    }
}
