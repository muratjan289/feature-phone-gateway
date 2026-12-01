package com.murat.featurephone.service;


import com.murat.featurephone.persistence.entity.TelegramChatEntity;
import com.murat.featurephone.persistence.entity.TelegramMessageEntity;
import com.murat.featurephone.persistence.repository.TelegramChatRepository;
import com.murat.featurephone.persistence.repository.TelegramMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class TelegramMessageService {

    private final TelegramMessageRepository telegramMessageRepository;

    @Transactional
    public void saveOrUpdate(
            Long internalChatId,
            Long telegramMessageId,
            Long senderId,
            String text,
            Boolean outgoing,
            LocalDateTime sentAt,
            String contentType

    ){

        telegramMessageRepository.upsertMessage(  internalChatId,
                telegramMessageId,
                senderId,
                text,
                outgoing,
                sentAt,
                contentType
        );


    }
}
