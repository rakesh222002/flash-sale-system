package com.flash_sale.order_catalog_api.consumer;

import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import com.flash_sale.order_catalog_api.model.Order;
import com.flash_sale.order_catalog_api.repository.OrderRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.Map;

@Component
public class OrderEventConsumer {

    private static final Duration ORDER_CACHE_TTL = Duration.ofSeconds(300);
    private static final String COMPLETED_STATUS = "COMPLETED";

    private final OrderRepository orderRepository;
    private final StringRedisTemplate redisTemplate;

    public OrderEventConsumer(OrderRepository orderRepository, StringRedisTemplate redisTemplate) {
        this.orderRepository = orderRepository;
        this.redisTemplate = redisTemplate;
    }

    @KafkaListener(topics = "order-events")
    @Transactional
    public void consume(BuyOrderResponse event) {
        if (event == null || event.orderId() == null || event.userId() == null || event.productId() == null) {
            throw new IllegalArgumentException("Order event must include orderId, userId, and productId");
        }

        if (!orderRepository.existsById(event.orderId())) {
            Order order = new Order();
            order.setId(event.orderId());
            order.setUserId(event.userId());
            order.setProductId(event.productId());
            order.setStatus(COMPLETED_STATUS);

            orderRepository.save(order);
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                String redisKey = "orders:" + event.orderId();
                redisTemplate.opsForHash().putAll(redisKey, Map.of(
                        "user_id", event.userId(),
                        "order_status", COMPLETED_STATUS
                ));
                if (!Boolean.TRUE.equals(redisTemplate.expire(redisKey, ORDER_CACHE_TTL))) {
                    throw new IllegalStateException("Could not set order cache expiration");
                }
            }
        });
    }
}
