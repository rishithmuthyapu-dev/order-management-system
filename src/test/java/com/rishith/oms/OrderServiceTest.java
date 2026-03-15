package com.rishith.oms;

import com.rishith.oms.dto.*;
import com.rishith.oms.exception.*;
import com.rishith.oms.kafka.OrderEventProducer;
import com.rishith.oms.model.*;
import com.rishith.oms.repository.OrderRepository;
import com.rishith.oms.service.OrderService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock private OrderRepository orderRepository;
    @Mock private OrderEventProducer eventProducer;
    @InjectMocks private OrderService orderService;

    private CreateOrderRequest validRequest;

    @BeforeEach
    void setUp() {
        validRequest = CreateOrderRequest.builder()
            .customerId("CUST-001")
            .shippingAddress("123 Main St, Sunnyvale, CA")
            .items(List.of(OrderItemRequest.builder()
                .productId("PROD-001")
                .productName("Laptop")
                .quantity(1)
                .unitPrice(new BigDecimal("999.99"))
                .build()))
            .build();
    }

    @Test
    @DisplayName("Should create order successfully and publish Kafka event")
    void createOrder_success() {
        Order savedOrder = Order.builder()
            .id(UUID.randomUUID())
            .customerId("CUST-001")
            .status(OrderStatus.PENDING)
            .totalAmount(new BigDecimal("999.99"))
            .shippingAddress("123 Main St, Sunnyvale, CA")
            .items(new ArrayList<>())
            .build();

        when(orderRepository.save(any(Order.class))).thenReturn(savedOrder);

        OrderResponse response = orderService.createOrder(validRequest);

        assertThat(response).isNotNull();
        assertThat(response.getCustomerId()).isEqualTo("CUST-001");
        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
        verify(eventProducer, times(1)).publishOrderEvent(any());
    }

    @Test
    @DisplayName("Should throw OrderNotFoundException when order not found")
    void getOrderById_notFound() {
        UUID id = UUID.randomUUID();
        when(orderRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.getOrderById(id))
            .isInstanceOf(OrderNotFoundException.class)
            .hasMessageContaining(id.toString());
    }

    @Test
    @DisplayName("Should throw InvalidOrderStateException for invalid status transition")
    void updateStatus_invalidTransition() {
        UUID id = UUID.randomUUID();
        Order order = Order.builder().id(id).status(OrderStatus.DELIVERED).items(new ArrayList<>()).build();
        when(orderRepository.findById(id)).thenReturn(Optional.of(order));

        UpdateOrderStatusRequest request = new UpdateOrderStatusRequest(OrderStatus.PENDING);

        assertThatThrownBy(() -> orderService.updateOrderStatus(id, request))
            .isInstanceOf(InvalidOrderStateException.class);
    }

    @Test
    @DisplayName("Should cancel a PENDING order successfully")
    void cancelOrder_success() {
        UUID id = UUID.randomUUID();
        Order order = Order.builder().id(id).status(OrderStatus.PENDING)
            .customerId("CUST-001").totalAmount(BigDecimal.TEN).items(new ArrayList<>()).build();
        when(orderRepository.findById(id)).thenReturn(Optional.of(order));
        when(orderRepository.save(any())).thenReturn(order);

        assertThatCode(() -> orderService.cancelOrder(id)).doesNotThrowAnyException();
        verify(eventProducer, times(1)).publishOrderEvent(any());
    }

    @Test
    @DisplayName("Should throw exception when cancelling a shipped order")
    void cancelOrder_alreadyShipped() {
        UUID id = UUID.randomUUID();
        Order order = Order.builder().id(id).status(OrderStatus.SHIPPED).items(new ArrayList<>()).build();
        when(orderRepository.findById(id)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(id))
            .isInstanceOf(InvalidOrderStateException.class)
            .hasMessageContaining("shipped");
    }
}
