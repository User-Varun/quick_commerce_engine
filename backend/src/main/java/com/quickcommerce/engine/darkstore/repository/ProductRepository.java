package com.quickcommerce.engine.darkstore.repository;

import com.quickcommerce.engine.darkstore.model.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {


    Optional<Product> findByDarkStoreIdAndNameAndActiveTrue(Long darkStoreId, String name);

    Optional<Product> findByDarkStoreIdAndIdAndActiveTrue(Long id, long productId);

    List<Product> findByDarkStoreIdAndActiveTrue(long darkStoreId);

    @Query("select p from Product p join fetch p.darkStore order by p.darkStore.id, p.id")
    List<Product> findAllWithDarkStore();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :productId")
    Optional<Product> findByIdForUpdate(@Param("productId") Long productId);
}
