package com.quickcommerce.engine.order.dto;

import com.quickcommerce.engine.common.enums.Status;
import lombok.Data;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
public class PlacedOrderResponseDTO {

    private long orderId;
    private long customerId;
    private long darkstoreId;
    private long addressId;
    private Status status;
    private double totalAmount;
    private Instant createdAt;
    private Instant statusUpdatedAt;
    List<OrderItemDTO> orderItems = new ArrayList<>();

}

