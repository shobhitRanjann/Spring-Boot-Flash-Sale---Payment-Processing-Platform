# Flash Sale & Payment Processing Platform

## Architecture Overview

This is a **microservices** implementation (Option A) of the Flash Sale platform. All incoming traffic is routed via a robust **Spring Cloud API Gateway** running on port `8080`. Under the hood, each service is an independent Spring Boot application with its own MySQL database, communicating via REST (synchronous) and Kafka (asynchronous).

### Architecture Diagram (ASCII)

```
  ┌──────────────┐     
  │    Client    │     
  └──────┬───────┘     
         │ Port 8080
         ▼
  ┌──────────────┐
  │ API Gateway  │ 
  └──────┬───────┘
         │
         ├───────────────────────────┬───────────────────────────┐
         │ /api/products             │ /api/orders               │ /api/payments
         ▼                           ▼                           ▼
  ┌──────────────────┐        ┌──────────────────┐        ┌──────────────────┐
  │ product-service  │        │  order-service   │        │ payment-service  │
  │ :8081            │        │  :8082           │        │  :8083           │
  │ (MySQL: product) │        │  (MySQL: order)  │        │ (MySQL: payment) │
  │ (Redis: locks)   │        └────────┬─────────┘        └────────┬─────────┘
  └────────┬─────────┘                 │                           │
           ▲                           │ REST                      │ REST
           │ reserve/release/confirm   ▼                           ▼
           └───────────────────────────┴───────────────────────────┘
                                       │
                                       │ Kafka: payment.requested
                                       ▼
                              ┌─────────────────────────────────────┐
                              │     payment-processor-service       │
                              │     :8084   (Redis: dedup)          │
                              └─────────────────────────────────────┘

  Infrastructure: MySQL :3306 | Redis :6379 | Kafka :9092
```

### Services

| Service | Port | DB | Responsibilities |
|---|---|---|---|
| gateway-service | 8080 | None | API Gateway, unified entry point and HTTP request routing |
| product-service | 8081 | flashsale_product | Product CRUD, inventory reservation with distributed lock |
| order-service | 8082 | flashsale_order | Order lifecycle, expiry scheduler, payment result consumer |
| payment-service | 8083 | flashsale_payment | Payment initiation, Kafka producer, payment result consumer |
| payment-processor-service | 8084 | None | Simulates payment gateway, 80/20 random outcome |

### Event Flow

```
POST /api/payments
       │
       ▼
payment-service ──[payment.requested]──▶ payment-processor-service
                                                  │
                             ┌────────────────────┴─────────────────────┐
                             ▼                                           ▼
                    [payment.success]                          [payment.failed]
                    ┌────────┴───────────────┐          ┌──────┴────────────────┐
                    ▼                        ▼           ▼                       ▼
             payment-service          order-service  payment-service        order-service
            (status→SUCCESS)       (status→CONFIRMED   (status→FAILED)     (status→PAYMENT_FAILED)
                                   confirm inventory)                       release inventory)
```

## Design Decisions

1. **Microservice per bounded context** — Product, Order, Payment, and Payment Processor each own their schema and lifecycle.
2. **Synchronous REST for reservation** — order-service calls product-service synchronously to ensure inventory is reserved atomically before an order record is created.
3. **Pessimistic DB locking + Redisson** — product-service uses both `@Lock(PESSIMISTIC_WRITE)` and a Redisson `RLock` to prevent concurrent oversell.
4. **Idempotency via DB unique constraint** — `idempotencyKey` has a unique index on both `orders` and `payments` tables; no external cache needed for order/payment idempotency.
5. **Redis dedup in processor** — payment-processor-service uses Redis `SETNX` (setIfAbsent) to skip duplicate `payment.requested` events.
6. **Async expiry scheduler** — order-service runs a scheduler every 30 seconds to expire `PAYMENT_PENDING` orders past their `expiresAt` and release inventory via REST call to product-service.

## Assumptions

- `saleStartTime` and `saleEndTime` in the product define the valid order window. Orders placed outside this window are rejected.
- A user can order a product only once (`UNIQUE(userId, productId)` in orders table).
- Payment amount must exactly match `order.totalAmount`.
- The `forceStatus` field in the payment request is for integration testing only; in production it would be omitted.
- Services are deployed on the same network (Docker Compose internal DNS or localhost).

## Trade-offs

| Decision | Benefit | Cost |
|---|---|---|
| Microservices | Independent scaling, fault isolation | More operational complexity, inter-service HTTP calls |
| Synchronous inventory reservation | Atomic reservation, simple rollback | order-service is coupled to product-service availability |
| DB-based idempotency | No cache dependency for orders/payments | Slightly slower than Redis cache |
| No API Gateway / Service Discovery | Simpler setup | Service URLs hardcoded in config; no load balancing |

## Prerequisites

- Java 21
- Maven 3.9+
- Docker & Docker Compose (for infra)
- MySQL 8.x (if running without Docker)
- Redis 7.x (if running without Docker)
- Apache Kafka 3.x (if running without Docker)

## Quick Start (Docker Compose — Infrastructure Only)

Start just the infrastructure services:

```bash
cd fulfilled
docker-compose up mysql redis zookeeper kafka -d
```

Wait until healthy, then run each service:

```bash
# Terminal 1
cd product-service && mvn spring-boot:run

# Terminal 2
cd order-service && mvn spring-boot:run

# Terminal 3
cd payment-service && mvn spring-boot:run

# Terminal 4
cd payment-processor-service && mvn spring-boot:run

# Terminal 5 (API Gateway)
cd gateway-service && mvn spring-boot:run
```

## Manual Setup (No Docker)

### 1. MySQL

```sql
CREATE DATABASE flashsale_product;
CREATE DATABASE flashsale_order;
CREATE DATABASE flashsale_payment;
```

### 2. Build all modules

```bash
cd fulfilled
mvn clean install -DskipTests
```

### 3. Run services

Each service reads from environment variables (see `.env.example`). You can export them or pass via `-D`:

```bash
# product-service
cd product-service
mvn spring-boot:run -Dspring-boot.run.jvmArguments="-DDB_URL=jdbc:mysql://localhost:3306/flashsale_product?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"

# order-service
cd order-service
mvn spring-boot:run

# payment-service
cd payment-service
mvn spring-boot:run

# payment-processor-service
cd payment-processor-service
mvn spring-boot:run

# gateway-service (API Gateway)
cd gateway-service
mvn spring-boot:run
```

## Running Tests

```bash
# All modules
mvn test

# Single module
cd order-service && mvn test
```

## API Endpoints

### product-service (port 8081)

| Method | Path | Description |
|---|---|---|
| POST | /api/products | Create a product |
| GET | /api/products/{id} | Get product details |

**Create Product:**
```bash
curl -X POST http://localhost:8081/api/products \
  -H "Content-Type: application/json" \
  -d '{
    "name": "iPhone 17",
    "price": 100000,
    "stock": 10,
    "saleStartTime": "2026-01-01T00:00:00",
    "saleEndTime": "2099-12-31T23:59:59"
  }'
```

### order-service (port 8082)

| Method | Path | Description |
|---|---|---|
| POST | /api/orders | Place an order |
| GET | /api/orders/{orderId} | Get order details |

**Place Order:**
```bash
curl -X POST http://localhost:8082/api/orders \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: ORDER-KEY-001" \
  -d '{
    "userId": 101,
    "productId": 1,
    "quantity": 1
  }'
```

### payment-service (port 8083)

| Method | Path | Description |
|---|---|---|
| POST | /api/payments | Initiate payment |
| GET | /api/payments/{paymentId} | Get payment details |

**Initiate Payment (force SUCCESS):**
```bash
curl -X POST http://localhost:8083/api/payments \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: PAY-KEY-001" \
  -d '{
    "orderId": "ORD-1",
    "amount": 100000,
    "paymentMethod": "UPI",
    "forceStatus": "SUCCESS"
  }'
```

## Swagger UI

| Service | URL |
|---|---|
| product-service | http://localhost:8081/swagger-ui.html |
| order-service | http://localhost:8082/swagger-ui.html |
| payment-service | http://localhost:8083/swagger-ui.html |

## Kafka Topics

| Topic | Producer | Consumer |
|---|---|---|
| payment.requested | payment-service | payment-processor-service |
| payment.requested.retry | payment-processor-service (on retry) | payment-processor-service |
| payment.requested.dlq | — | Manual inspection |
| payment.success | payment-processor-service | order-service, payment-service |
| payment.failed | payment-processor-service | order-service, payment-service |

## Environment Variables

| Variable | Default | Description |
|---|---|---|
| DB_URL | jdbc:mysql://localhost:3306/flashsale_xxx... | JDBC URL (per service) |
| DB_USER | root | MySQL username |
| DB_PASSWORD | root | MySQL password |
| REDIS_HOST | localhost | Redis host |
| REDIS_PORT | 6379 | Redis port |
| KAFKA_BOOTSTRAP_SERVERS | localhost:9092 | Kafka broker address |
| PRODUCT_SERVICE_URL | http://localhost:8081 | product-service base URL (used by order-service) |
| ORDER_SERVICE_URL | http://localhost:8082 | order-service base URL (used by payment-service) |

## Postman Collection

Import `flash-sale.postman_collection.json` into Postman for pre-built requests for all endpoints.
