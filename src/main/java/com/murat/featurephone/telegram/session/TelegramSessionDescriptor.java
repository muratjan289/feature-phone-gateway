package com.murat.featurephone.telegram.session;


import java.util.UUID;

public record TelegramSessionDescriptor(
        UUID sessionId,
        Long gatewayUserId
) {
}
