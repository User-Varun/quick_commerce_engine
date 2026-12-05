package com.quickcommerce.engine.customer.repository;

import com.quickcommerce.engine.customer.model.CustomerAddress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, Long> {
    List<CustomerAddress> findAllByCustomer_Id(long customerId);
}
