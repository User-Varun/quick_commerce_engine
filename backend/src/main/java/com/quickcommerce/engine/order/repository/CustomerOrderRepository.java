package com.quickcommerce.engine.order.repository;

import com.quickcommerce.engine.order.model.CustomerOrder;
import com.quickcommerce.engine.order.model.OrderStatus;
import com.quickcommerce.engine.order.model.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    Optional<CustomerOrder> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);
    Optional<CustomerOrder> findByIdAndCustomerId(Long orderId, Long customerId);
    List<CustomerOrder> findAllByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o where o.id = :id")
    Optional<CustomerOrder> findLockedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from CustomerOrder o
            where o.status in :statuses
              and o.paymentStatus = :paymentStatus
              and o.statusUpdatedAt < :cutoff
            """)
    List<CustomerOrder> findOrdersForFulfillment(
            @Param("statuses") Collection<OrderStatus> statuses,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("cutoff") Instant cutoff);
}
