package com.quickcommerce.engine.order.model;

import com.quickcommerce.engine.common.enums.Status;
import com.quickcommerce.engine.customer.model.CustomerAddress;
import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.darkstore.model.DarkStore;
import jakarta.persistence.*;
import lombok.Data;


import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Data
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @ManyToOne( fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id" , nullable = false)
    private CustomerProfile customer;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "darkstore_id" , nullable = false)
    private DarkStore darkstore;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name="address_id" , nullable = false)
    private CustomerAddress address;

    @Column(nullable = false)
    private Status status;

    @Column(nullable = false)
    private double totalAmount;

    @Column(name = "next_status_at")
    private Instant nextStatusAt;

    @Column(name = "simulation_cancellation", nullable = false, columnDefinition = "boolean default false")
    private boolean simulationCancellation;

    @OneToMany(mappedBy = "order" , cascade = CascadeType.ALL)
    private List<OrderItem> orderItems = new ArrayList<>();


    private Instant createdAt;

    @Column(name = "status_updated_at")
    private Instant statusUpdatedAt;
}
