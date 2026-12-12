package com.murat.featurephone.telegram;

import org.drinkless.tdlib.TdApi;

import java.util.UUID;

public record TelegramNewMessageEvent(

        UUID internalAccountId,
        TdApi.Message message
) {
}
