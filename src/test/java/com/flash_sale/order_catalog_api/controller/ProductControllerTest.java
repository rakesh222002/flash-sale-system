package com.flash_sale.order_catalog_api.controller;

import com.flash_sale.order_catalog_api.dto.CreateProductRequest;
import com.flash_sale.order_catalog_api.dto.ProductResponse;
import com.flash_sale.order_catalog_api.exception.GlobalExceptionHandler;
import com.flash_sale.order_catalog_api.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import(GlobalExceptionHandler.class)
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    @Test
    void createProduct_returns201WithLocationAndProduct() throws Exception {
        UUID id = UUID.randomUUID();
        Instant saleStart = Instant.parse("2026-12-15T10:00:00Z");
        ProductResponse response = new ProductResponse(
                id,
                "Gaming Mouse",
                25,
                new BigDecimal("59.99"),
                Instant.parse("2026-12-01T10:00:00Z"),
                saleStart
        );
        when(productService.create(any(CreateProductRequest.class))).thenReturn(response);

        CreateProductRequest request = new CreateProductRequest(
                "Gaming Mouse",
                25,
                new BigDecimal("59.99"),
                saleStart
        );

        mockMvc.perform(post("/api/v1/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/products/" + id))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Gaming Mouse"))
                .andExpect(jsonPath("$.stock").value(25))
                .andExpect(jsonPath("$.price").value(59.99));
    }

    @Test
    void getProduct_returns200WithProduct() throws Exception {
        UUID id = UUID.randomUUID();
        ProductResponse response = new ProductResponse(
                id,
                "Gaming Mouse",
                25,
                new BigDecimal("59.99"),
                Instant.parse("2026-12-01T10:00:00Z"),
                Instant.parse("2026-12-15T10:00:00Z")
        );
        when(productService.getById(id)).thenReturn(response);

        mockMvc.perform(get("/api/v1/products/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.name").value("Gaming Mouse"))
                .andExpect(jsonPath("$.stock").value(25))
                .andExpect(jsonPath("$.price").value(59.99));
    }
}
