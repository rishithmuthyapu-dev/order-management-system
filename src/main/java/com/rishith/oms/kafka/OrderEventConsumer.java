package com.rishith.oms.kafka;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class OrderEventConsumer {

    @KafkaListener(topics = "${kafka.topic.order-events}", groupId = "${spring.kafka.consumer.group-id}")
    public void consumeOrderEvent(
            @Payload OrderEvent event,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset) {

        log.info("Consumed order event: type={}, orderId={}, customerId={}, partition={}, offset={}",
            event.getEventType(), event.getOrderId(), event.getCustomerId(), partition, offset);

        switch (event.getEventType()) {
            case "ORDER_CREATED"         -> handleOrderCreated(event);
            case "ORDER_STATUS_UPDATED"  -> handleOrderStatusUpdated(event);
            case "ORDER_CANCELLED"       -> handleOrderCancelled(event);
            default -> log.warn("Unknown event type: {}", event.getEventType());
        }
    }

    private void handleOrderCreated(OrderEvent event) {
        log.info("Processing new order: id={}, amount={}", event.getOrderId(), event.getTotalAmount());
        // Downstream: trigger inventory reservation, send confirmation email, etc.
    }

    private void handleOrderStatusUpdated(OrderEvent event) {
        log.info("Order status changed: id={}, newStatus={}", event.getOrderId(), event.getStatus());
        // Downstream: notify customer, update fulfillment system, etc.
    }

    private void handleOrderCancelled(OrderEvent event) {
        log.info("Order cancelled: id={}", event.getOrderId());
        // Downstream: release inventory, initiate refund, etc.
    }
}
