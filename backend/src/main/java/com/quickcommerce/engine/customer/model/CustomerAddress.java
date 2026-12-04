package com.quickcommerce.engine.customer.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "customer_addresses")
@Getter
@Setter
public class CustomerAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private double longitude;

    private double latitude;



    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false , name = "customer_id")
    private CustomerProfile customer;

    private Boolean isDefault;
}
