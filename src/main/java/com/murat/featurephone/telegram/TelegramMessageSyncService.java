package com.murat.featurephone.telegram;


import com.murat.featurephone.persistence.entity.TelegramChatEntity;
import com.murat.featurephone.service.TelegramMessageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.drinkless.tdlib.TdApi;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramMessageSyncService {

    private final TelegramTdClient telegramTdClient;
    private final TelegramMessageService telegramMessageService;



    public void syncMessages(TelegramChatEntity chat)throws Exception{

        TdApi.Messages messages = telegramTdClient
                .getChatHistory(chat.getTelegramChatId(), 20)
                .get(30, TimeUnit.SECONDS);

        for (TdApi.Message message : messages.messages) {
           persistMessage(chat.getId(), message);
        }

        log.info(
                "Telegram messages synchronized: telegramChatId={}, count={}",
                chat.getTelegramChatId(),
                messages.messages.length
        );
    }

    public void persistMessage(Long internalChatId, TdApi.Message message) {

        telegramMessageService.saveOrUpdate(
                internalChatId,
                message.id,
                extractSenderId(message),
                extractText(message),
                message.isOutgoing,
                LocalDateTime.ofInstant(
                        Instant.ofEpochSecond(message.date),
                        ZoneOffset.UTC
                ),
                message.content.getClass().getSimpleName()
        );
    }
    private Long extractSenderId(TdApi.Message message) {
        if (message.senderId instanceof TdApi.MessageSenderUser sender) {
            return sender.userId;
        }
        if (message.senderId instanceof TdApi.MessageSenderChat sender) {
            return sender.chatId;
        }
        return null;

    }

    private String extractText(TdApi.Message message) {
        if (message.content instanceof TdApi.MessageText messageText) {
            return messageText.text.text;
        }

        return null;

    }
}
