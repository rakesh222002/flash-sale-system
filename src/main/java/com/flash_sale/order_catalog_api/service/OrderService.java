package com.flash_sale.order_catalog_api.service;

import com.flash_sale.order_catalog_api.dto.BuyOrderRequest;
import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderStatusResponse;
import com.flash_sale.order_catalog_api.exception.BadRequestException;
import com.flash_sale.order_catalog_api.exception.OrderNotFoundException;
import com.flash_sale.order_catalog_api.model.Order;
import com.flash_sale.order_catalog_api.repository.OrderRepository;
import com.flash_sale.order_catalog_api.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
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
    private static final String COMPLETED_STATUS = "COMPLETED";

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StringRedisTemplate redisTemplate;
    private final RedisScript<Long> createOrderScript;
    private final OrderEventPublisher orderEventPublisher;
    private final boolean disableCache;

    public OrderService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            StringRedisTemplate redisTemplate,
            OrderEventPublisher orderEventPublisher,
            @Value("${app.profile.disable-cache:false}") boolean disableCache
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.redisTemplate = redisTemplate;
        this.orderEventPublisher = orderEventPublisher;
        this.disableCache = disableCache;

        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("static/scripts/create_order.lua"));
        script.setResultType(Long.class);
        this.createOrderScript = script;
    }

    @Transactional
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
        String orderStatus = PENDING_STATUS;
        if (disableCache) {
            if (productRepository.decrementStockIfAvailable(request.productId()) == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock");
            }

            Order order = new Order();
            order.setId(orderId);
            order.setUserId(userId);
            order.setProductId(request.productId());
            order.setStatus(COMPLETED_STATUS);
            orderRepository.save(order);
            orderStatus = COMPLETED_STATUS;
        } else {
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
        }

        BuyOrderResponse response = new BuyOrderResponse(orderId, userId, request.productId(), orderStatus);
        if (!disableCache) {
            orderEventPublisher.publish(response);
        }
        return response;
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
