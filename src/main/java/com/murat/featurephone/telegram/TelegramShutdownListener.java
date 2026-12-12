package com.murat.featurephone.telegram;

import com.murat.featurephone.telegram.session.TelegramSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Integrates Telegram session shutdown with the Spring
 * application context lifecycle.
 */
@Component
@RequiredArgsConstructor
public class TelegramShutdownListener {

    private final TelegramSessionManager sessionManager;

    /**
     * Initiates graceful Telegram session shutdown before
     * regular application context destruction.
     */
    @Order(Ordered.HIGHEST_PRECEDENCE)
    @EventListener(ContextClosedEvent.class)
    public void onContextClosed() {

        sessionManager.shutdown();
    }
}