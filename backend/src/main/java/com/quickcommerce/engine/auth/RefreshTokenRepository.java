package com.quickcommerce.engine.auth;

import com.quickcommerce.engine.auth.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken , Long> {
    Optional<RefreshToken> findByTokenIdAndRevokedFalse(String tokenId);

    @Modifying
    @Transactional
    @Query(
            """
                    update RefreshToken rt
                    set rt.revoked = true
                    where rt.user.id = :userId
                  """)
    void revokeAllByUser(@Param("userId") Long userId);
}
