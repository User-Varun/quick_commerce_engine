package com.quickcommerce.engine.order.dto;

import lombok.Data;

@Data
public class OrderItemDTO {

    private long productId;
    private String productName;
    private Integer quantity;
    private double unitPrice;

}
