package com.flash_sale.order_catalog_api.service;

import com.flash_sale.order_catalog_api.dto.CreateOutboxEventRequest;
import com.flash_sale.order_catalog_api.dto.OutboxEventResponse;
import com.flash_sale.order_catalog_api.dto.PatchOutboxEventRequest;
import com.flash_sale.order_catalog_api.exception.BadRequestException;
import com.flash_sale.order_catalog_api.exception.OutboxEventNotFoundException;
import com.flash_sale.order_catalog_api.model.OutboxEvent;
import com.flash_sale.order_catalog_api.util.OutboxEventStatus;
import com.flash_sale.order_catalog_api.repository.OutboxEventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OutboxEventService {

    private static final int AGGREGATE_TYPE_MAX_LENGTH = 64;
    private static final int AGGREGATE_ID_MAX_LENGTH = 128;
    private static final int EVENT_TYPE_MAX_LENGTH = 64;

    private final OutboxEventRepository outboxEventRepository;

    public OutboxEventService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public OutboxEventResponse create(CreateOutboxEventRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }

        String aggregateType = requireNonBlank(request.aggregateType(), "aggregateType", AGGREGATE_TYPE_MAX_LENGTH);
        String aggregateId = requireNonBlank(request.aggregateId(), "aggregateId", AGGREGATE_ID_MAX_LENGTH);
        String eventType = requireNonBlank(request.eventType(), "eventType", EVENT_TYPE_MAX_LENGTH);
        if (request.payload() == null) {
            throw new BadRequestException("payload is required");
        }
        int retryCount = validateRetryCount(request.retryCount(), 0);

        OutboxEvent event = new OutboxEvent();
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setPayload(new HashMap<>(request.payload()));
        event.setStatus(request.status() != null ? request.status() : OutboxEventStatus.PENDING);
        event.setRetryCount(retryCount);
        event.setLastError(request.lastError());
        event.setPublishedAt(request.publishedAt());

        OutboxEvent saved = outboxEventRepository.save(event);
        return OutboxEventResponse.from(saved);
    }

    public Page<OutboxEventResponse> getAll(OutboxEventStatus status, Pageable pageable) {
        Page<OutboxEvent> page = status != null
                ? outboxEventRepository.findByStatus(status, pageable)
                : outboxEventRepository.findAll(pageable);
        return page.map(OutboxEventResponse::from);
    }

    public List<OutboxEventResponse> findByStatus(OutboxEventStatus status) {
        if (status == null) {
            throw new BadRequestException("status is required");
        }
        return outboxEventRepository.findByStatusOrderByCreatedAtAsc(status)
                .stream()
                .map(OutboxEventResponse::from)
                .toList();
    }

    public OutboxEventResponse getById(UUID id) {
        return OutboxEventResponse.from(findEventOrThrow(id));
    }

    @Transactional
    public OutboxEventResponse patch(UUID id, PatchOutboxEventRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }

        OutboxEvent event = findEventOrThrow(id);

        if (request.aggregateType() != null) {
            event.setAggregateType(requireNonBlank(request.aggregateType(), "aggregateType", AGGREGATE_TYPE_MAX_LENGTH));
        }

        if (request.aggregateId() != null) {
            event.setAggregateId(requireNonBlank(request.aggregateId(), "aggregateId", AGGREGATE_ID_MAX_LENGTH));
        }

        if (request.eventType() != null) {
            event.setEventType(requireNonBlank(request.eventType(), "eventType", EVENT_TYPE_MAX_LENGTH));
        }

        if (request.payload() != null) {
            event.setPayload(new HashMap<>(request.payload()));
        }

        if (request.retryCount() != null) {
            event.setRetryCount(validateRetryCount(request.retryCount(), 0));
        }

        if (request.lastError() != null) {
            event.setLastError(request.lastError());
        }

        if (request.publishedAt() != null) {
            event.setPublishedAt(request.publishedAt());
        }

        if (request.status() != null) {
            event.setStatus(request.status());
            if (request.status() == OutboxEventStatus.PUBLISHED
                    && request.publishedAt() == null
                    && event.getPublishedAt() == null) {
                event.setPublishedAt(Instant.now());
            }
        }

        OutboxEvent saved = outboxEventRepository.save(event);
        return OutboxEventResponse.from(saved);
    }

    @Transactional
    public void delete(UUID id) {
        OutboxEvent event = findEventOrThrow(id);
        outboxEventRepository.delete(event);
    }

    private OutboxEvent findEventOrThrow(UUID id) {
        return outboxEventRepository.findById(id)
                .orElseThrow(() -> new OutboxEventNotFoundException(id));
    }

    private String requireNonBlank(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(fieldName + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    private int validateRetryCount(Integer retryCount, int defaultValue) {
        if (retryCount == null) {
            return defaultValue;
        }
        if (retryCount < 0) {
            throw new BadRequestException("retryCount must be greater than or equal to 0");
        }
        return retryCount;
    }
}
