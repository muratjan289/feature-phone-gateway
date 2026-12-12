package com.murat.featurephone.telegram.session;

public record TelegramSessionState(
        TelegramSessionStatus status,
        Long internalAccountId
) {
}
