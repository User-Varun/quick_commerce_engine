package com.quickcommerce.engine.order;

import com.quickcommerce.engine.auth.service.CustomUserDetails;
import com.quickcommerce.engine.common.enums.Status;
import com.quickcommerce.engine.common.exceptions.InvalidArgumentException;
import com.quickcommerce.engine.common.exceptions.ProductNotFoundException;
import com.quickcommerce.engine.darkstore.model.Product;
import com.quickcommerce.engine.darkstore.repository.ProductRepository;
import com.quickcommerce.engine.order.dto.OrderStatusUpdateDTO;
import com.quickcommerce.engine.order.event.OrderStatusChangedEvent;
import com.quickcommerce.engine.order.model.Order;
import com.quickcommerce.engine.order.model.OrderItem;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderFulfillmentService {

    private static final List<Status> ACTIVE_STATUSES = List.of(
            Status.PLACED,
            Status.PACKING,
            Status.PACKED,
            Status.OUT_FOR_DELIVERY,
            Status.DELIVERED
    );

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${orders.simulation.step-delay-ms:10000}")
    private long stepDelayMs;

    @Transactional
    public int advanceDueOrders(Instant now) {
        List<Order> dueOrders = orderRepository.findDueOrdersForUpdate(
                now,
                ACTIVE_STATUSES,
                PageRequest.of(0, 50));

        for (Order order : dueOrders) {
            Status nextStatus = order.isSimulationCancellation() && order.getStatus() == Status.PLACED
                    ? Status.CANCELLED
                    : nextStatus(order.getStatus());
            if (nextStatus == Status.DELIVERED || nextStatus == Status.CANCELLED) {
                reconcileReservedStock(order, nextStatus == Status.CANCELLED);
            }

            order.setStatus(nextStatus);
            order.setStatusUpdatedAt(now);
            order.setNextStatusAt(nextStatus == Status.DELIVERED || nextStatus == Status.CANCELLED
                    ? null
                    : now.plusMillis(stepDelayMs));
            publishUpdate(order, now);
        }
        return dueOrders.size();
    }

    @Transactional
    public OrderStatusUpdateDTO cancelOrder(CustomUserDetails user, long orderId) {
        if (!"CUSTOMER".equals(user.getRole())) {
            throw new AccessDeniedException("Only customers can cancel orders.");
        }

        Order order = orderRepository.findByIdAndCustomer_Id(orderId, user.getRoleId())
                .orElseThrow(() -> new InvalidArgumentException("Order not found."));
        if (order.getStatus() != Status.PLACED) {
            throw new InvalidArgumentException("Only placed orders can be cancelled.");
        }

        Instant now = Instant.now();
        reconcileReservedStock(order, true);
        order.setStatus(Status.CANCELLED);
        order.setStatusUpdatedAt(now);
        order.setNextStatusAt(null);
        publishUpdate(order, now);
        return new OrderStatusUpdateDTO(order.getId(), order.getStatus(), now);
    }

    private void reconcileReservedStock(Order order, boolean restoreOnHand) {
        List<Long> productIds = order.getOrderItems().stream()
                .map(item -> item.getProduct().getId())
                .distinct()
                .sorted()
                .toList();

        for (Long productId : productIds) {
            Product product = productRepository.findByIdForUpdate(productId)
                    .orElseThrow(() -> new ProductNotFoundException("Product not found: " + productId));
            int quantity = order.getOrderItems().stream()
                    .filter(item -> item.getProduct().getId().equals(productId))
                    .mapToInt(OrderItem::getQuantity)
                    .sum();
            if (product.getReservedQuantity() < quantity) {
                throw new IllegalStateException(
                        "Reserved quantity is lower than order quantity for product " + productId);
            }

            product.setReservedQuantity(product.getReservedQuantity() - quantity);
            if (restoreOnHand) {
                product.setOnHandQuantity(product.getOnHandQuantity() + quantity);
            }
        }
    }

    private Status nextStatus(Status status) {
        return switch (status) {
            case PLACED -> Status.PACKING;
            case PACKING -> Status.PACKED;
            case PACKED -> Status.OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY -> Status.DELIVERED;
            default -> throw new IllegalStateException("Cannot advance terminal order status: " + status);
        };
    }

    private void publishUpdate(Order order, Instant updatedAt) {
        eventPublisher.publishEvent(new OrderStatusChangedEvent(
                order.getCustomer().getUser().getEmail(),
                new OrderStatusUpdateDTO(order.getId(), order.getStatus(), updatedAt)));
    }
}
