package com.quickcommerce.engine.order;

import com.quickcommerce.engine.order.model.Order;
import com.quickcommerce.engine.common.enums.Status;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from Order o
            where o.nextStatusAt <= :now
              and o.status in :statuses
            order by o.nextStatusAt asc, o.id asc
            """)
    List<Order> findDueOrdersForUpdate(
            @Param("now") Instant now,
            @Param("statuses") List<Status> statuses,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findByIdAndCustomer_Id(Long orderId, Long customerId);
}
