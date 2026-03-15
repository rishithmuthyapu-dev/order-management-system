package com.rishith.oms.service;

import com.rishith.oms.dto.*;
import com.rishith.oms.exception.*;
import com.rishith.oms.kafka.*;
import com.rishith.oms.model.*;
import com.rishith.oms.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderEventProducer eventProducer;

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        log.info("Creating order for customer: {}", request.getCustomerId());

        List<OrderItem> items = request.getItems().stream()
            .map(i -> OrderItem.builder()
                .productId(i.getProductId())
                .productName(i.getProductName())
                .quantity(i.getQuantity())
                .unitPrice(i.getUnitPrice())
                .build())
            .toList();

        BigDecimal total = items.stream()
            .map(i -> i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        Order order = Order.builder()
            .customerId(request.getCustomerId())
            .status(OrderStatus.PENDING)
            .items(items)
            .totalAmount(total)
            .shippingAddress(request.getShippingAddress())
            .build();

        Order saved = orderRepository.save(order);
        log.info("Order created with id: {}", saved.getId());

        eventProducer.publishOrderEvent(OrderEvent.builder()
            .orderId(saved.getId())
            .customerId(saved.getCustomerId())
            .status(saved.getStatus())
            .totalAmount(saved.getTotalAmount())
            .eventType("ORDER_CREATED")
            .eventTimestamp(LocalDateTime.now())
            .build());

        return toResponse(saved);
    }

    @Cacheable(value = "orders", key = "#id")
    public OrderResponse getOrderById(UUID id) {
        return orderRepository.findById(id)
            .map(this::toResponse)
            .orElseThrow(() -> new OrderNotFoundException(id));
    }

    public Page<OrderResponse> getOrdersByCustomer(String customerId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        return orderRepository.findByCustomerId(customerId, pageable).map(this::toResponse);
    }

    @Transactional
    @CacheEvict(value = "orders", key = "#id")
    public OrderResponse updateOrderStatus(UUID id, UpdateOrderStatusRequest request) {
        Order order = orderRepository.findById(id)
            .orElseThrow(() -> new OrderNotFoundException(id));

        validateStatusTransition(order.getStatus(), request.getStatus());

        order.setStatus(request.getStatus());
        Order updated = orderRepository.save(order);
        log.info("Order {} status updated to {}", id, request.getStatus());

        eventProducer.publishOrderEvent(OrderEvent.builder()
            .orderId(updated.getId())
            .customerId(updated.getCustomerId())
            .status(updated.getStatus())
            .totalAmount(updated.getTotalAmount())
            .eventType("ORDER_STATUS_UPDATED")
            .eventTimestamp(LocalDateTime.now())
            .build());

        return toResponse(updated);
    }

    @Transactional
    @CacheEvict(value = "orders", key = "#id")
    public void cancelOrder(UUID id) {
        Order order = orderRepository.findById(id)
            .orElseThrow(() -> new OrderNotFoundException(id));

        if (order.getStatus() == OrderStatus.SHIPPED || order.getStatus() == OrderStatus.DELIVERED) {
            throw new InvalidOrderStateException("Cannot cancel an order that is already shipped or delivered");
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        eventProducer.publishOrderEvent(OrderEvent.builder()
            .orderId(order.getId())
            .customerId(order.getCustomerId())
            .status(OrderStatus.CANCELLED)
            .totalAmount(order.getTotalAmount())
            .eventType("ORDER_CANCELLED")
            .eventTimestamp(LocalDateTime.now())
            .build());

        log.info("Order {} cancelled", id);
    }

    private void validateStatusTransition(OrderStatus current, OrderStatus next) {
        boolean valid = switch (current) {
            case PENDING    -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED  -> next == OrderStatus.PROCESSING || next == OrderStatus.CANCELLED;
            case PROCESSING -> next == OrderStatus.SHIPPED;
            case SHIPPED    -> next == OrderStatus.DELIVERED;
            default         -> false;
        };
        if (!valid) {
            throw new InvalidOrderStateException(
                String.format("Cannot transition order from %s to %s", current, next));
        }
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
            .map(i -> OrderItemResponse.builder()
                .id(i.getId())
                .productId(i.getProductId())
                .productName(i.getProductName())
                .quantity(i.getQuantity())
                .unitPrice(i.getUnitPrice())
                .build())
            .toList();

        return OrderResponse.builder()
            .id(order.getId())
            .customerId(order.getCustomerId())
            .status(order.getStatus())
            .items(itemResponses)
            .totalAmount(order.getTotalAmount())
            .shippingAddress(order.getShippingAddress())
            .createdAt(order.getCreatedAt())
            .updatedAt(order.getUpdatedAt())
            .build();
    }
}
