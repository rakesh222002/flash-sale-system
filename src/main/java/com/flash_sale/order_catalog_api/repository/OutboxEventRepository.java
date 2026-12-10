package com.flash_sale.order_catalog_api.repository;

import com.flash_sale.order_catalog_api.model.OutboxEvent;
import com.flash_sale.order_catalog_api.util.OutboxEventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    List<OutboxEvent> findByStatus(OutboxEventStatus status);

    Page<OutboxEvent> findByStatus(OutboxEventStatus status, Pageable pageable);

    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxEventStatus status);
}
