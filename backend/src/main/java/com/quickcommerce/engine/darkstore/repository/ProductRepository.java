package com.quickcommerce.engine.darkstore.repository;

import com.quickcommerce.engine.darkstore.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {


    Optional<Product> findByDarkStoreIdAndNameAndActiveTrue(Long darkStoreId, String name);

    Optional<Product> findByDarkStoreIdAndIdAndActiveTrue(Long id, long productId);

    List<Product> findByDarkStoreIdAndActiveTrue(long darkStoreId);
}
