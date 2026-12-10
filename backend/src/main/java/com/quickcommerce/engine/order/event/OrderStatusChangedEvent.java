package com.quickcommerce.engine.order.event;

import com.quickcommerce.engine.order.dto.OrderStatusUpdateDTO;

public record OrderStatusChangedEvent(String customerEmail, OrderStatusUpdateDTO update) {
}
