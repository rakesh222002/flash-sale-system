package com.flash_sale.order_catalog_api.controller;

import com.flash_sale.order_catalog_api.dto.BuyOrderRequest;
import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderStatusResponse;
import com.flash_sale.order_catalog_api.service.OrderService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/buy")
    public ResponseEntity<BuyOrderResponse> buy(@RequestBody BuyOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.buy(request));
    }

    @GetMapping
    public ResponseEntity<Page<OrderResponse>> getAll(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(orderService.getAll(pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getById(id));
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<OrderStatusResponse> getStatus(@PathVariable UUID id) {
        return ResponseEntity.ok(orderService.getStatusById(id));
    }
}
