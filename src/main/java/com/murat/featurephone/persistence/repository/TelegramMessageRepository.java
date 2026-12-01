package com.murat.featurephone.persistence.repository;


import com.murat.featurephone.persistence.entity.TelegramMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;



public interface TelegramMessageRepository  extends JpaRepository<TelegramMessageEntity, Long> {

    @Modifying
    @Query(value = """
INSERT INTO telegram_message(
telegram_chat_id,
telegram_message_id,
sender_id,
text,
outgoing,
sent_at,
content_type
)
VALUES (
:internalChatId,
:telegramMessageId,
:senderId,
:text,
:outgoing,
:sentAt,
:contentType
)
ON CONFLICT (telegram_chat_id, telegram_message_id)
DO UPDATE SET 
    sender_id = EXCLUDED.sender_id,
    text = EXCLUDED.text,
    outgoing = EXCLUDED.outgoing,
    sent_at = EXCLUDED.sent_at,
    content_type = EXCLUDED.content_type
""", nativeQuery = true)
    int upsertMessage(
            @Param("internalChatId") Long internalChatId,
            @Param("telegramMessageId") Long telegramMessageId,
            @Param("senderId") Long senderId,
            @Param("text") String text,
            @Param("outgoing") Boolean outgoing,
            @Param("sentAt") LocalDateTime sentAt,
            @Param("contentType") String contentType

    );

    Optional<TelegramMessageEntity> findByChatIdAndTelegramMessageId(Long internalChatId, Long telegramMessageId);

    List<TelegramMessageEntity> findTop20ByChatIdOrderByTelegramMessageIdDesc(Long internalChatId);


}
