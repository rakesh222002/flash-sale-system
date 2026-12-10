package com.flash_sale.order_catalog_api.util;

public class OrderCatalogApiConstants {
    public enum OutboxEventStatus {
        PENDING,
        PUBLISHED,
        FAILED
    };

    public enum ProductStatus {
        ACTIVE,
        INACTIVE,
        ARCHIVED
    }

}
