package com.quickcommerce.engine.order.dto;

import com.quickcommerce.engine.order.model.CustomerOrder;
import com.quickcommerce.engine.order.model.OrderStatus;
import com.quickcommerce.engine.order.model.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        Long darkStoreId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        Instant createdAt,
        Instant statusUpdatedAt,
        List<OrderItemResponse> items
) {
    public static OrderResponse from(CustomerOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getDarkStore().getId(),
                order.getStatus(),
                order.getPaymentStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                order.getStatusUpdatedAt(),
                order.getItems().stream()
                        .map(item -> new OrderItemResponse(
                                item.getProduct().getId(),
                                item.getProductName(),
                                item.getQuantity(),
                                item.getUnitPrice()))
                        .toList()
        );
    }
}
