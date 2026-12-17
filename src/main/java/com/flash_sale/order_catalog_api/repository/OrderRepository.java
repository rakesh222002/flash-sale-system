package com.flash_sale.order_catalog_api.repository;

import com.flash_sale.order_catalog_api.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
}
