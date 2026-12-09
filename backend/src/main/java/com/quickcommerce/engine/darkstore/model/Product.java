package com.quickcommerce.engine.darkstore.model;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Data
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "darkstore_id", nullable = false)
    private DarkStore darkStore;


    private String name;


    @Column(nullable = false)
    private Integer onHandQuantity;

    @Column(nullable = false)
    private Integer reservedQuantity;

    @Column(nullable = false)
    private double price;

    @Column(nullable = false)
    private boolean active;

    // something to related with @Version (search about it)
}
