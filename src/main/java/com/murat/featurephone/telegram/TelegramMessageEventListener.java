package com.murat.featurephone.telegram;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramMessageEventListener {

    @Async("telegramUpdateExecutor")
    @EventListener
    public void handleNewMessage(TelegramNewMessageEvent event) {

        log.info(
                "Processing new Telegram message: chatId={}, messageId={}",
                event.message().chatId,
                event.message().id

        );
    }
}
