package com.quickcommerce.engine.inventory;

import com.quickcommerce.engine.darkstore.model.DarkStore;
import com.quickcommerce.engine.inventory.model.InventoryItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface DarkStoreInventoryRepository extends JpaRepository<InventoryItem, Long> {

    Optional<List<InventoryItem>> findAllByDarkStoreId(long darkStoreId);

    Optional<InventoryItem> findByDarkStoreIdAndProductId(long darkStoreId , long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItem i where i.darkStore.id = :storeId and i.product.id = :productId")
    Optional<InventoryItem> findLockedByDarkStoreIdAndProductId(
            @Param("storeId") long storeId,
            @Param("productId") long productId);
}
