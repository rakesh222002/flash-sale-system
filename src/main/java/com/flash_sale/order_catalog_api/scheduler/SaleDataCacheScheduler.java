package com.flash_sale.order_catalog_api.scheduler;

import com.flash_sale.order_catalog_api.model.Product;
import com.flash_sale.order_catalog_api.repository.ProductRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
public class SaleDataCacheScheduler {

    private final ProductRepository productRepository;
    private final StringRedisTemplate redisTemplate;

    public SaleDataCacheScheduler(
            ProductRepository productRepository,
            StringRedisTemplate redisTemplate
    ) {
        this.productRepository = productRepository;
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "${app.sale-data-cache.cron:*/30 * * * * *}")
    public void cacheSaleData() {
        Instant now = Instant.now();
        Instant fiveMinutesFromNow = now.plusSeconds(300);
        List<Product> products = productRepository.findAll();
        for (Product product : products) {
            if (product.getId() != null
                    && product.getStock() != null
                    && product.getSaleStartTime() != null
                    && !product.getSaleStartTime().isBefore(now)
                    && !product.getSaleStartTime().isAfter(fiveMinutesFromNow)) {
                boolean cached = Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(
                        "stock:" + product.getId(),
                        product.getStock().toString()
                ));
                if (cached) {
                    System.out.println("######## Cached stock for product " + product.getId() + ": " + product.getStock());
                }
            }
        }
    }
}
