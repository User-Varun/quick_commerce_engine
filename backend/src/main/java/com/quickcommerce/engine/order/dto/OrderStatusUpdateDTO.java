package com.quickcommerce.engine.order.dto;

import com.quickcommerce.engine.common.enums.Status;

import java.time.Instant;

public record OrderStatusUpdateDTO(long orderId, Status status, Instant updatedAt) {
}
