package com.quickcommerce.engine.customer.repository;

import com.quickcommerce.engine.customer.model.CustomerProfile;
import com.quickcommerce.engine.user.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<CustomerProfile , Long> {
    List<CustomerProfile> user(User user);

    Optional<CustomerProfile> findByUser_Id(long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CustomerProfile c where c.user.id = :userId")
    Optional<CustomerProfile> findLockedByUserId(@Param("userId") long userId);

}
