package com.flash_sale.order_catalog_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OrderCatalogApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(OrderCatalogApiApplication.class, args);
	}

}
