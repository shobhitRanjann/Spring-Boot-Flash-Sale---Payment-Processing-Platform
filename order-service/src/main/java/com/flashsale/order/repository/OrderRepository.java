package com.flashsale.order.repository;

import com.flashsale.order.entity.Order;
import com.flashsale.order.enums.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByOrderId(String orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.orderId = :orderId")
    Optional<Order> findByOrderIdWithLock(@Param("orderId") String orderId);

    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    boolean existsByUserIdAndProductId(Long userId, Long productId);
    List<Order> findByStatusAndExpiresAtBefore(OrderStatus status, LocalDateTime time);
}
