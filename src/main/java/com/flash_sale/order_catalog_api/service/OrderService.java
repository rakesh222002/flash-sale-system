package com.flash_sale.order_catalog_api.service;

import com.flash_sale.order_catalog_api.dto.BuyOrderRequest;
import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderStatusResponse;
import com.flash_sale.order_catalog_api.exception.BadRequestException;
import com.flash_sale.order_catalog_api.exception.OrderNotFoundException;
import com.flash_sale.order_catalog_api.model.Order;
import com.flash_sale.order_catalog_api.repository.OrderRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrderService {

    private static final int USER_ID_MAX_LENGTH = 100;
    private static final Duration ORDER_CACHE_TTL = Duration.ofSeconds(300);
    private static final String PENDING_STATUS = "PENDING";

    private final OrderRepository orderRepository;
    private final StringRedisTemplate redisTemplate;
    private final RedisScript<Long> createOrderScript;

    public OrderService(OrderRepository orderRepository, StringRedisTemplate redisTemplate) {
        this.orderRepository = orderRepository;
        this.redisTemplate = redisTemplate;

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("static/scripts/create_order.lua"));
        script.setResultType(Long.class);
        this.createOrderScript = script;
    }

    public BuyOrderResponse buy(BuyOrderRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.productId() == null) {
            throw new BadRequestException("productId is required");
        }
        if (request.userId() == null || request.userId().isBlank()) {
            throw new BadRequestException("userId must not be blank");
        }

        String userId = request.userId().trim();
        if (userId.length() > USER_ID_MAX_LENGTH) {
            throw new BadRequestException("userId must be at most " + USER_ID_MAX_LENGTH + " characters");
        }

        UUID orderId = UUID.randomUUID();
        Long result = redisTemplate.execute(
                createOrderScript,
                List.of("stock:" + request.productId(), "orders:" + orderId),
                userId
        );
        System.out.println("######## Order creation script result: " + result);
        if (result == null) {
            throw new IllegalStateException("Order creation script returned no result");
        }
        if (result == -1L) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
        }
        if (result < 0L) {
            throw new IllegalStateException("Order creation script returned an unexpected result");
        }

        return new BuyOrderResponse(orderId, userId, request.productId(), PENDING_STATUS);
    }

    public Page<OrderResponse> getAll(Pageable pageable) {
        return orderRepository.findAll(pageable).map(OrderResponse::from);
    }

    public OrderResponse getById(UUID id) {
        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        return OrderResponse.from(order);
    }

    public OrderStatusResponse getStatusById(UUID id) {
        String redisKey = "orders:" + id;
        Object cachedStatus = redisTemplate.opsForHash().get(redisKey, "order_status");
        if (cachedStatus instanceof String status && !status.isBlank()) {
            return new OrderStatusResponse(id, status);
        }

        Order order = orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
        redisTemplate.opsForHash().putAll(redisKey, Map.of(
                "user_id", order.getUserId(),
                "order_status", order.getStatus()
        ));
        if (!Boolean.TRUE.equals(redisTemplate.expire(redisKey, ORDER_CACHE_TTL))) {
            throw new IllegalStateException("Could not set order cache expiration");
        }

        return new OrderStatusResponse(id, order.getStatus());
    }
}
