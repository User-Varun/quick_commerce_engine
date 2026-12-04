package com.quickcommerce.engine.customer.dto;

import lombok.Data;

@Data
public class CartItemDto {
    private long itemId;
    private long productId;
    private int quantity;
    private String name;
    private double price;
    private String category;

}
