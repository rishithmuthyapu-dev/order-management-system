# Order Management System

A production-grade **Java 17 + Spring Boot 3** microservice for real-time order processing. Built to demonstrate enterprise backend patterns used at companies like Walmart, Amazon, and Google.

---

## Tech Stack

| Layer | Technology |
|-------|------------|
| Language | Java 17 |
| Framework | Spring Boot 3.2, Spring Data JPA |
| Messaging | Apache Kafka (event-driven, async) |
| Database | PostgreSQL |
| Cache | Redis (TTL-based order caching) |
| Containerization | Docker, Docker Compose |
| Orchestration | Kubernetes (3-replica deployment) |
| API Docs | Swagger UI / OpenAPI 3 |
| Monitoring | Actuator + Prometheus metrics |
| Testing | JUnit 5, Mockito |

---

## Architecture

```
Client
  │
  ▼
OrderController  (REST API)
  │
  ▼
OrderService     (Business logic, cache, state machine)
  │         │
  ▼         ▼
PostgreSQL  Redis        ←── cache (10 min TTL)
            │
            ▼
      Kafka Producer ──► order-events topic
                              │
                              ▼
                       OrderEventConsumer
                       (downstream processing)
```

### Key Design Decisions
- **State machine** enforces valid order transitions: `PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED`
- **Kafka idempotent producer** (`acks=all`, `enable.idempotence=true`) ensures exactly-once delivery
- **Redis caching** on `getOrderById` reduces DB load for hot order lookups
- **RFC 9457 ProblemDetail** for consistent error responses
- **Kubernetes readiness/liveness probes** via Spring Actuator

---

## Running Locally

### Prerequisites
- Java 17+, Maven, Docker Desktop

### Start all services
```bash
docker-compose up -d
```

### Run the app
```bash
./mvnw spring-boot:run
```

App runs at: http://localhost:8080  
Swagger UI: http://localhost:8080/swagger-ui.html  
Actuator: http://localhost:8080/actuator/health

---

## API Reference

### Create Order
```http
POST /api/v1/orders
Content-Type: application/json

{
  "customerId": "CUST-001",
  "shippingAddress": "123 Main St, Sunnyvale, CA",
  "items": [
    {
      "productId": "PROD-001",
      "productName": "Laptop",
      "quantity": 1,
      "unitPrice": 999.99
    }
  ]
}
```

### Get Order
```http
GET /api/v1/orders/{id}
```

### Get Customer Orders (paginated)
```http
GET /api/v1/orders/customer/{customerId}?page=0&size=10
```

### Update Status
```http
PATCH /api/v1/orders/{id}/status
Content-Type: application/json

{ "status": "CONFIRMED" }
```

### Cancel Order
```http
DELETE /api/v1/orders/{id}
```

---

## Running Tests
```bash
./mvnw test
```

---

## Kubernetes Deployment
```bash
kubectl apply -f k8s/deployment.yaml
kubectl get pods -l app=order-management-service
```

---

## Author
**Rishith Muthyapu**  
[linkedin.com/in/rishith-muthyapu](https://linkedin.com/in/rishith-muthyapu) | rishitmuthyapu@gmail.com
