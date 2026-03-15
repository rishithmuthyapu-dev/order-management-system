package com.rishith.oms.kafka;

import com.rishith.oms.model.OrderStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OrderEvent {
    private UUID orderId;
    private String customerId;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private LocalDateTime eventTimestamp;
    private String eventType; // ORDER_CREATED, ORDER_STATUS_UPDATED, ORDER_CANCELLED
}
