# **Flash Sale & Payment Processing Platform**

## **1\. Problem Statement**

Design and implement a backend system for a Flash Sale platform.

The platform sells products with limited inventory during a fixed sale window.

During the sale:

* Thousands of users may attempt to purchase the same product simultaneously.  
* Inventory must never be oversold.  
* Payments are processed asynchronously.  
* Payment requests may be duplicated.  
* Payment gateway callbacks may be delivered multiple times.  
* Orders should expire if payment is not completed within a specified time.  
* The system must handle failures gracefully and maintain consistency.

The solution should be designed as a production-oriented backend application.

---

## **2\. Definitions**

### **Flash Sale**

A limited-time sales event where products are sold with restricted inventory.

Example:

```
Product: iPhone 17
Available Inventory: 100
Sale Window: 10:00 AM - 12:00 PM
```

Only 100 successful purchases can be completed.

---

### **Inventory Reservation**

Before payment processing begins, inventory should be reserved.

Example:

```
Available Inventory = 10

User places order for 2 units

Available Inventory = 8
Reserved Inventory = 2
```

Reserved inventory should be released if payment fails or expires.

---

### **Idempotency**

A request should produce the same result when submitted multiple times using the same idempotency key.

Example:

```
Request #1
Idempotency-Key: ABC123

Order Created Successfully

Request #2
Idempotency-Key: ABC123

Return existing order response
Do not create a second order
```

---

### **Payment Processing**

Payment processing should be asynchronous.

Example:

```
Order Created
      |
      v
Payment Requested
      |
      +----> Payment Failed
      |
      v
Payment Successful
      |
      v
Order Confirmed
```

---

### **Dead Letter Queue (DLQ)**

Failed Kafka messages that cannot be processed after retries should be moved to a Dead Letter Queue for later investigation.

---

## **3\. Input**

### **3.1 Product Definition**

The system should support products with the following information:

```json
{
  "name": "iPhone 17",
  "price": 100000,
  "stock": 100,
  "saleStartTime": "2026-06-01T10:00:00",
  "saleEndTime": "2026-06-01T12:00:00"
}
```

---

### **3.2 Order Request**

## 

```json
{
  "userId": 101,
  "productId": 1,
  "quantity": 2
}
```

Request Header:

```
Idempotency-Key: ABC123
```

---

### **3.3 Payment Request**

## 

```json
{
  "orderId": "ORD-1001",
  "amount": 200000,
  "paymentMethod": "UPI"
}
```

---

## **4\. Business Requirements**

### **4.1 Product Management**

Implement APIs to:

* Create Product  
* Get Product Details

---

### **4.2 Order Management**

Implement APIs to:

* Create Order  
* Get Order Details

### **Rules**

* Orders can only be placed during active sale window.  
* Inventory must be reserved before payment.  
* Same user can purchase a product only once.  
* Inventory must never become negative.  
* Order creation must be idempotent.

---

### **4.3 Payment Processing**

Implement APIs to:

* Initiate Payment  
* Get Payment Details

### **Rules**

* Only pending orders can be paid.  
* Payment amount must match order amount.  
* Duplicate payment requests should not create duplicate payments.  
* Payment requests must be idempotent.

---

### **4.4 Order Lifecycle**

The following states should be supported:

```
PENDING
PAYMENT_PENDING
PAYMENT_SUCCESS
PAYMENT_FAILED
CONFIRMED
FAILED
EXPIRED
REFUNDED
```

---

### **4.5 Inventory Reservation Expiry**

Reserved inventory should automatically expire after 2 minutes if payment is not completed.

Example:

```
Inventory Reserved
      |
      v
No Payment Received
      |
      v
2 Minutes Elapsed
      |
      v
Release Inventory
Mark Order Expired
```

---

### **4.6 Failure Handling**

The solution should handle the following scenarios:

### **Scenario 1**

Payment fails.

Expected:

```
Release Reserved Inventory
Mark Order as PAYMENT_FAILED
```

### **Scenario 2**

Payment timeout occurs.

Expected:

```
Release Reserved Inventory
Mark Order as EXPIRED
```

### **Scenario 3**

Kafka processing fails.

Expected:

```
Retry Processing
Move to DLQ after retry exhaustion
```

### **Scenario 4**

Duplicate Kafka event received.

Expected:

```
No Duplicate Processing
System remains consistent
```

### **Scenario 5**

Same idempotency key received with different payload.

Expected:

```
Reject Request
Return Error Response
```

---

## **4.7 Payment Processor Service**

Develop a specialized component to emulate external payment gateway operations.

This service must manage transaction processing via asynchronous Kafka messaging.

---

### **Responsibilities**

The Payment Processor is tasked with:

* Consuming payment.requested events from the message broker.  
* Emulating third-party gateway transaction logic.  
* Generating success or failure outcomes.  
* Broadcasting transaction results back to Kafka.  
* Updating internal payment record status.  
* Maintaining strict idempotency across all operations.

---

### **Payment Processing Flow**

```
Order Created
      |
      v
payment.requested
      |
      v
Payment Processor
      |
      +----> payment.failed
      |
      v
payment.success
```

---

### **Payment Simulation Modes**

The implementation must facilitate these operational modes:

### **Mode 1 \- Random Processing**

```
80% SUCCESS
20% FAILURE
```

Stochastically determine the outcome based on the defined distribution.

### **Mode 2 \- Forced Status**

Manual override via API for integration testing.

Example:

```json
{
  "orderId": "ORD-1001",
  "amount": 200000,
  "paymentMethod": "UPI",
  "forceStatus": "SUCCESS"
}
```

Permitted values: SUCCESS, FAILED.

Expected Outcome:

```
SUCCESS -> publish payment.success
FAILED  -> publish payment.failed
```

---

### **Idempotency Requirement**

Ensure identical processing results for redundant event delivery.

Example:

```
Duplicate payment.requested event

Expected:
Process exactly once
No redundant payment records
```

---

### **Failure Scenarios**

Address the following edge cases:

### **Scenario 1**

Payment completes, but downstream confirmation fails.

Recovery options include:

* Automated retries  
* Compensating transactions  
* Refund orchestration

### **Scenario 2**

Service interruption during execution.

Safety mechanisms:

* Kafka consumer offsets/retries  
* Idempotent logic  
* Post-restart state reconciliation

---

### **Implementation Approach**

The processor may be structured as:

### **Option A**

Decoupled Spring Boot microservices interacting via message bus.

### **Option B**

Internal module within a monolithic application context.

Justify the selected architecture and associated trade-offs within the documentation.

## **5\. Concurrency Requirement**

Assume:

```
Product Stock = 10
```

and

```
50 Concurrent Users
```

attempt to purchase the product simultaneously.

Expected Result:

```
Maximum Successful Orders = 10
Inventory Never Negative
No Duplicate Orders
```

---

## **6\. What Is Expected**

### **6.1 Functional Expectations**

Build a solution that:

* Supports product creation.  
* Supports order creation.  
* Supports payment processing.  
* Reserves inventory before payment.  
* Handles payment failures.  
* Handles inventory release.  
* Supports asynchronous processing using Kafka.  
* Prevents duplicate order creation.  
* Prevents duplicate payment creation.  
* Handles concurrency safely.

---

### **6.2 Technical Expectations**

### **Backend**

* Java 17+  
* Spring Boot  
* Spring Data JPA

### **Storage**

* PostgreSQL or MySQL

### **Cache**

* Redis

### **Messaging**

* Kafka

### **Design**

* Proper layered architecture  
* SOLID principles  
* Appropriate design patterns  
* Clean code practices

### **Error Handling**

* Global exception handling  
* Proper validation

### **Testing**

Include:

* Unit Tests  
* Integration Tests

At minimum cover:

* Successful order flow  
* Payment failure flow  
* Duplicate request handling  
* Concurrent order placement  
* Idempotency validation

---

## **7\. Deliverables**

Please submit:

### **Source Code**

Git repository containing complete implementation.

### **README**

Include:

* Setup Instructions  
* Design Decisions  
* Assumptions  
* Tradeoffs

### **Architecture Diagram**

Show:

* Application  
* Database  
* Redis  
* Kafka  
* Event Flow

### **API Documentation**

Swagger/OpenAPI preferred.

### **Postman Collection**

Provide API examples.

### **Environment Setup**

Provide:

```
.env.example
```

---

## **8\. AI Usage Disclosure**

AI tools may be used.

Please provide:

```
AI_USAGE.md
```

containing:

* AI tools used  
* Where AI was used  
* Generated code/design sections  
* Manually implemented sections

---

## **9\. Bonus (Optional)**

The following are optional:

* Docker Compose  
* Distributed Locking  
* Outbox Pattern  
* DLQ Reprocessing  
* Refund Workflow  
* Metrics & Monitoring  
* Rate Limiting  
* Performance Testing  
* Observability

---

## **10\. Evaluation Criteria**

We will evaluate:

* Architecture & Design  
* Code Quality  
* Spring Boot Fundamentals  
* Database Design  
* Redis Usage  
* Kafka Usage  
* Concurrency Handling  
* Idempotency  
* Error Handling  
* Testing  
* Documentation

A clean, reliable, and well-explained solution is preferred over an overly complex implementation.

