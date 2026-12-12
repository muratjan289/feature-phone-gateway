package com.murat.featurephone.persistence.repository;

import com.murat.featurephone.persistence.entity.TelegramAccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TelegramAccountRepository extends JpaRepository<TelegramAccountEntity, Long> {

    List<TelegramAccountEntity> findAllUserById(Long userId);

    Optional<TelegramAccountEntity> findByUserIdAndTelegramUserId(
            Long gatewayUserId, Long telegramUserId);


    @Modifying
    @Query(value = """
        INSERT INTO telegram_account (
            user_id,
            telegram_user_id
        )
        VALUES (
            :gatewayUserId,
            :telegramUserId
        )
        ON CONFLICT (user_id, telegram_user_id)
        DO NOTHING
        """, nativeQuery = true)
    int insertIfAbsent(
            @Param("gatewayUserId") Long gatewayUserId,
            @Param("telegramUserId") Long telegramUserId
    );






}
