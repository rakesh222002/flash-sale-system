package com.flash_sale.order_catalog_api.repository;

import com.flash_sale.order_catalog_api.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID> {
}
