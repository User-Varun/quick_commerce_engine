package com.quickcommerce.engine.order.dto;

import lombok.Data;

import java.util.List;

@Data
public class PlaceOrderRequestDTO {
    private List<OrderItemDTO> orderItems;
    private long darkStoreId;
    private long addressId;
}
