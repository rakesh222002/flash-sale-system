package com.flash_sale.order_catalog_api.exception;

import java.util.UUID;

public class OutboxEventNotFoundException extends RuntimeException {

    public OutboxEventNotFoundException(UUID id) {
        super("Outbox event not found with id: " + id);
    }
}
