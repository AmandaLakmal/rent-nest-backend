package com.rentnest.rentnest.repository;

import com.rentnest.rentnest.entity.UserToken;
import com.rentnest.rentnest.entity.enums.TokenType;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {
    Optional<UserToken> findByTokenHashAndType(String tokenHash, TokenType type);

    /** Locks the row, so two requests cannot use the same link. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from UserToken t where t.tokenHash = :hash and t.type = :type")
    Optional<UserToken> findForUse(String hash, TokenType type);

    @Modifying
    @Query("update UserToken t set t.usedAt = :now where t.userId = :userId and t.type = :type and t.usedAt is null")
    void cancelUnused(Long userId, TokenType type, Instant now);
}
