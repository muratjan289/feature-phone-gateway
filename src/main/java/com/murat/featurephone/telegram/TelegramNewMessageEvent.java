package com.murat.featurephone.telegram;

import org.drinkless.tdlib.TdApi;

public record TelegramNewMessageEvent(


        TdApi.Message message
) {
}
