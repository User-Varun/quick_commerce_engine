package com.quickcommerce.engine.order.dto;

import java.math.BigDecimal;

public record OrderItemResponse(Long productId, String name, int quantity, BigDecimal unitPrice) {
}
