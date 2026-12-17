package com.flash_sale.order_catalog_api.controller;

import com.flash_sale.order_catalog_api.dto.BuyOrderRequest;
import com.flash_sale.order_catalog_api.dto.BuyOrderResponse;
import com.flash_sale.order_catalog_api.dto.OrderStatusResponse;
import com.flash_sale.order_catalog_api.exception.GlobalExceptionHandler;
import com.flash_sale.order_catalog_api.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OrderController.class)
@Import(GlobalExceptionHandler.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OrderService orderService;

    @Test
    void buyOrder_returns201WithOrder() throws Exception {
        UUID productId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        BuyOrderResponse response = new BuyOrderResponse(orderId, "user-123", productId, "PENDING");
        when(orderService.buy(any(BuyOrderRequest.class))).thenReturn(response);

        BuyOrderRequest request = new BuyOrderRequest("user-123", productId);

        mockMvc.perform(post("/api/v1/orders/buy")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.userId").value("user-123"))
                .andExpect(jsonPath("$.productId").value(productId.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void getOrderStatus_returns200WithStatus() throws Exception {
        UUID orderId = UUID.randomUUID();
        when(orderService.getStatusById(orderId))
                .thenReturn(new OrderStatusResponse(orderId, "COMPLETED"));

        mockMvc.perform(get("/api/v1/orders/{id}/status", orderId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
