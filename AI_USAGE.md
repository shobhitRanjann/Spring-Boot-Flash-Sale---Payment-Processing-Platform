# **AI Usage Disclosure**

In compliance with the **AI Usage Disclosure** guidelines, this document details the usage of artificial intelligence tools during the design, implementation, and testing of the **Flash Sale & Payment Processing Platform**.

---

## **1. AI Tools Used**
* **Anthropic Claude & Google Gemini**: Used as pair programming assistants for architectural planning, code reviews, logic refinement, and boilerplate generation.
* **GitHub Copilot**: Used as an in-editor completion tool for writing routine boilerplate code.

---

## **2. Where AI Was Used**
AI was leveraged to accelerate development across several phases:
* **Architectural Decoupling**: Structuring the decoupled microservices (Option A) and mapping synchronous REST vs. asynchronous Kafka message flows.
* **Standard Boilerplate & DTOs**: Creating basic JPA Entity mappings, Controller skeletons, Exception handling structures, and Data Transfer Objects (DTOs).
* **Spring Kafka Configuration**: Creating routine producer and consumer config beans.
* **Test Case Generation**: Writing baseline unit tests for service layers and mock configurations.

---

## **3. AI-Generated & Assisted Sections**
* **Entities & Repositories**: Basic structure of `Product`, `Order`, and `Payment` JPA entities.
* **Boilerplate Controllers**: Standard REST controllers mapping endpoints for products, orders, and payments.
* **Kafka Consumers/Producers**: Initial implementation of consumers with `@RetryableTopic` and `@DltHandler` in the `payment-processor-service`.
* **Redisson distributed lock templates**: Initial configuration beans for the Redisson client.

---

## **4. Manually Implemented & Customized Sections**
While AI assisted in boilerplate and layout creation, critical domain logic and systems-level designs were **manually crafted and optimized** to ensure correctness under high-concurrency pressure:
* **Strict Concurrency Controls**: Integrating `@Lock(LockModeType.PESSIMISTIC_WRITE)` at the database level and a Redisson distributed `RLock` in `product-service` to reliably prevent overselling during simultaneous requests.
* **Robust Idempotency with Payload Verification**: Designing database-level unique constraints for `idempotencyKey` and calculating an `idempotencyPayloadHash` using SHA-256 to reject requests where the key is reused but the request body differs (Scenario 5).
* **State Machine & Expiry Race Handling**: Implementing thread-safe transitions within `OrderService` to prevent race conditions between incoming Kafka success/failed callbacks and the 30-second automated database expiry scheduler.
* **Integration Tests (Concurrency & Idempotency)**: Writing complex integration tests like `OrderTransitionIntegrationTest` using `CountDownLatch` and multi-threaded executors to emulate real-world race conditions.
* **API Gateway & Environment Setup**: Designing and integrating a Spring Cloud API Gateway (`gateway-service`) running on port `8080` to unify routing endpoints, updating `docker-compose.yml` configurations, preparing `.env.example`, mapping services in the Postman collection, and documenting the architecture.
