package com.murat.featurephone.telegram.dto;

import com.murat.featurephone.telegram.session.TelegramSessionStatus;

import java.util.UUID;

/**
 * Represents a Telegram session available to a gateway user.=
 */
public record TelegramSessionDto(
        UUID sessionId,
        TelegramSessionStatus status
) {
}
