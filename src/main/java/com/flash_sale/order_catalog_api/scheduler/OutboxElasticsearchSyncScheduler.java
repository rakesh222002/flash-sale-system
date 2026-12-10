package com.flash_sale.order_catalog_api.scheduler;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.Result;
import co.elastic.clients.elasticsearch.core.DeleteRequest;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.UpdateRequest;
import com.flash_sale.order_catalog_api.dto.OutboxEventResponse;
import com.flash_sale.order_catalog_api.dto.PatchOutboxEventRequest;
import com.flash_sale.order_catalog_api.service.OutboxEventService;
import com.flash_sale.order_catalog_api.util.OutboxEventStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class OutboxElasticsearchSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxElasticsearchSyncScheduler.class);

    private final OutboxEventService outboxEventService;
    private final ElasticsearchClient elasticsearchClient;
    private final String productsIndex;
    private final int maxRetries;

    public OutboxElasticsearchSyncScheduler(
            OutboxEventService outboxEventService,
            ElasticsearchClient elasticsearchClient,
            @Value("${app.elasticsearch.index.products:flash-sale-products}") String productsIndex,
            @Value("${app.outbox.publisher.max-retries:5}") int maxRetries
    ) {
        this.outboxEventService = outboxEventService;
        this.elasticsearchClient = elasticsearchClient;
        this.productsIndex = productsIndex;
        this.maxRetries = maxRetries;
    }

    @Scheduled(cron = "${app.outbox.publisher.cron:*/5 * * * * *}")
    public void syncPendingOutboxEvents() {
        List<OutboxEventResponse> pendingEvents = outboxEventService.findByStatus(OutboxEventStatus.PENDING);
        if (pendingEvents.isEmpty()) {
            return;
        }

        log.debug("Found {} pending outbox event(s) to sync to Elasticsearch index '{}'",
                pendingEvents.size(), productsIndex);

        for (OutboxEventResponse event : pendingEvents) {
            syncSingleEvent(event);
        }
    }

    private void syncSingleEvent(OutboxEventResponse event) {
        try {
            String documentId = resolveDocumentId(event);
            String operation = event.eventType().toString();

            if (operation == null || operation.isEmpty()) {
                throw new IllegalArgumentException("Unsupported outbox eventType: " + event.eventType());
            }

            switch (operation) {
                case "CREATED" -> indexDocument(documentId, requirePayload(event));
                case "UPDATED" -> updateDocument(documentId, requirePayload(event));
                case "DELETED" -> deleteDocument(documentId);
            }

            outboxEventService.patch(
                    event.id(),
                    new PatchOutboxEventRequest(
                            null, null, null, null,
                            OutboxEventStatus.PUBLISHED,
                            null, null,
                            Instant.now()
                    )
            );
            log.info("Synced outbox event {} ({}) for document '{}' to Elasticsearch index '{}'",
                    event.id(), event.eventType(), documentId, productsIndex);
        } catch (Exception ex) {
            recordFailure(event, ex);
        }
    }

    private String resolveDocumentId(OutboxEventResponse event) {
        if (event.aggregateId() == null || event.aggregateId().isBlank()) {
            throw new IllegalArgumentException("aggregateId is required for outbox event " + event.id());
        }
        return event.aggregateId();
    }

    private Map<String, Object> requirePayload(OutboxEventResponse event) {
        if (event.payload() == null) {
            throw new IllegalArgumentException(
                    "payload is required for eventType '" + event.eventType() + "' (eventId=" + event.id() + ")"
            );
        }
        return event.payload();
    }

    private void indexDocument(String documentId, Map<String, Object> payload) throws IOException {
        IndexRequest<Map<String, Object>> request = IndexRequest.of(i -> i
                .index(productsIndex)
                .id(documentId)
                .document(payload)
        );
        elasticsearchClient.index(request);
    }

    @SuppressWarnings("unchecked")
    private void updateDocument(String documentId, Map<String, Object> payload) throws IOException {
        UpdateRequest<Map<String, Object>, Map<String, Object>> request = UpdateRequest.of(u -> u
                .index(productsIndex)
                .id(documentId)
                .doc(payload)
                .docAsUpsert(true)
        );
        elasticsearchClient.update(request, (Class<Map<String, Object>>) (Class<?>) Map.class);
    }

    private void deleteDocument(String documentId) throws IOException {
        DeleteRequest request = DeleteRequest.of(d -> d
                .index(productsIndex)
                .id(documentId)
        );
        DeleteResponse response = elasticsearchClient.delete(request);
        if (response.result() == Result.NotFound) {
            log.info("Document '{}' not found during delete in Elasticsearch index '{}'", documentId, productsIndex);
        }
    }

    private void recordFailure(OutboxEventResponse event, Exception ex) {
        int currentRetries = event.retryCount() != null ? event.retryCount() : 0;
        int nextRetries = currentRetries + 1;
        OutboxEventStatus nextStatus = nextRetries >= maxRetries
                ? OutboxEventStatus.FAILED
                : OutboxEventStatus.PENDING;

        String errorMessage = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
        log.error("Failed to sync outbox event {} to Elasticsearch (attempt {}/{}): {}",
                event.id(), nextRetries, maxRetries, errorMessage, ex);

        outboxEventService.patch(
                event.id(),
                new PatchOutboxEventRequest(
                        null, null, null, null,
                        nextStatus,
                        nextRetries,
                        errorMessage,
                        null
                )
        );
    }
}
