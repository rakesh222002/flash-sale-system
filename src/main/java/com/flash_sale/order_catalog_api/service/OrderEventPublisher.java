package com.flash_sale.order_catalog_api.service;

import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderEventPublisher.class);
    private static final String ORDER_EVENTS_TOPIC = "order-events";

    private final KafkaTemplate<String, BuyOrderResponse> kafkaTemplate;

    public OrderEventPublisher(KafkaTemplate<String, BuyOrderResponse> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(BuyOrderResponse event) {
        String orderId = event.orderId().toString();
        kafkaTemplate.send(ORDER_EVENTS_TOPIC, orderId, event)
                .whenComplete((result, exception) -> {
                    if (exception != null) {
                        log.error("Failed to publish order event for order {}", orderId, exception);
                    }
                });
        System.out.print("###### published kafka db post event for order: " + orderId);
    }
}
