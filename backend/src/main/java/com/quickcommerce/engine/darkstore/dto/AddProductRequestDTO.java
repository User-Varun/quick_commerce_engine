package com.quickcommerce.engine.darkstore.dto;

import lombok.Data;

@Data
public class AddProductRequestDTO {

    private long darkStoreId;

    private String name;

    private Integer quantity;

    private double price;
}
