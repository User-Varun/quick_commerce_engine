package com.quickcommerce.engine.darkstore.repository;

import com.quickcommerce.engine.darkstore.model.DarkStore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DarkStoreRepository extends JpaRepository<DarkStore, Long> {

    List<DarkStore> findAllByOrderByIdAsc();
}
