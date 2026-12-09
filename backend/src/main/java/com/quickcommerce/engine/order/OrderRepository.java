package com.quickcommerce.engine.order;

import com.quickcommerce.engine.order.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);
}
