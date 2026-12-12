package com.murat.featurephone.persistence.repository;


import com.murat.featurephone.persistence.entity.TelegramSessionEntity;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TelegramSessionRepository extends JpaRepository<TelegramSessionEntity, UUID> {


    Optional<TelegramSessionEntity> findByIdAndGatewayUserId(
            UUID sessionId,
            Long gatewayUserId

    );

    List<TelegramSessionEntity> findAllByRestoreEnabledTrue();
    Optional<TelegramSessionEntity>
    findByTelegramAccountIdAndRestoreEnabledTrue(
            Long internalAccountId

    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s
            FROM TelegramSessionEntity s
            WHERE s.id = :sessionId
            AND s.gatewayUser.id = :gatewayUserId
            """)
     Optional<TelegramSessionEntity> findForUpdate(
             @Param("sessionId") UUID sessionId,
             @Param("gatewayUserId") Long gatewayUserId
     );

}
