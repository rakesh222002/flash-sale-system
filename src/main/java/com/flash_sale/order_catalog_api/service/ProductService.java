package com.flash_sale.order_catalog_api.service;

import com.flash_sale.order_catalog_api.dto.CreateOutboxEventRequest;
import com.flash_sale.order_catalog_api.dto.CreateProductRequest;
import com.flash_sale.order_catalog_api.dto.PatchProductRequest;
import com.flash_sale.order_catalog_api.dto.ProductResponse;
import com.flash_sale.order_catalog_api.exception.BadRequestException;
import com.flash_sale.order_catalog_api.exception.ProductNotFoundException;
import com.flash_sale.order_catalog_api.model.Product;
import com.flash_sale.order_catalog_api.repository.ProductRepository;
import com.flash_sale.order_catalog_api.util.OutboxEventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private static final int NAME_MAX_LENGTH = 255;

    private final ProductRepository productRepository;
    private final OutboxEventService outboxEventService;

    public ProductService(ProductRepository productRepository, OutboxEventService outboxEventService) {
        this.productRepository = productRepository;
        this.outboxEventService = outboxEventService;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }

        String name = requireNonBlank(request.name(), "name", NAME_MAX_LENGTH);
        BigDecimal price = validatePrice(request.price(), true);
        if (request.saleStartTime() == null) {
            throw new BadRequestException("saleStartTime is required");
        }

        Product product = new Product();
        product.setName(name);
        product.setPrice(price);
        product.setStock(request.stock() != null ? request.stock() : 0);
        product.setSaleStartTime(request.saleStartTime());

        Product saved = productRepository.save(product);
        outboxEventService.create(new CreateOutboxEventRequest(
                "Product",
                saved.getId().toString(),
                "CREATED",
                buildOutboxPayload(saved),
                OutboxEventStatus.PENDING,
                null,
                null,
                null
        ));
        return ProductResponse.from(saved);
    }

    public Page<ProductResponse> getAll(Pageable pageable) {
        return productRepository.findAll(pageable).map(ProductResponse::from);
    }

    public ProductResponse getById(UUID id) {
        return ProductResponse.from(findProductOrThrow(id));
    }

    @Transactional
    public ProductResponse patch(UUID id, PatchProductRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }

        Product product = findProductOrThrow(id);

        if (request.name() != null) {
            product.setName(requireNonBlank(request.name(), "name", NAME_MAX_LENGTH));
        }

        if (request.price() != null) {
            product.setPrice(validatePrice(request.price(), false));
        }

        if (request.stock() != null) {
            product.setStock(request.stock());
        }

        if (request.saleStartTime() != null) {
            product.setSaleStartTime(request.saleStartTime());
        }

        Product saved = productRepository.save(product);
        outboxEventService.create(new CreateOutboxEventRequest(
                "Product",
                saved.getId().toString(),
                "UPDATED",
                buildOutboxPayload(saved),
                OutboxEventStatus.PENDING,
                null,
                null,
                null
        ));
        return ProductResponse.from(saved);
    }

    @Transactional
    public void delete(UUID id) {
        Product product = findProductOrThrow(id);
        productRepository.delete(product);
        outboxEventService.create(new CreateOutboxEventRequest(
                "Product",
                id.toString(),
                "DELETED",
                new HashMap<>(),
                OutboxEventStatus.PENDING,
                null,
                null,
                null
        ));
    }

    private Map<String, Object> buildOutboxPayload(Product product) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("productId", product.getId().toString());
        payload.put("name", product.getName());
        payload.put("price", product.getPrice().toString());
        payload.put("stock", product.getStock());
        if (product.getCreatedAt() != null) {
            payload.put("createdAt", product.getCreatedAt().toString());
        }
        if (product.getSaleStartTime() != null) {
            payload.put("saleStartTime", product.getSaleStartTime().toString());
        }
        return payload;
    }

    private Product findProductOrThrow(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private String requireNonBlank(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(fieldName + " must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BadRequestException(fieldName + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    private BigDecimal validatePrice(BigDecimal price, boolean required) {
        if (price == null) {
            if (required) {
                throw new BadRequestException("price is required");
            }
            return null;
        }
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("price must be greater than or equal to 0");
        }
        return price;
    }
}
