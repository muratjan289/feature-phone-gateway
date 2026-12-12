package com.murat.featurephone.telegram;

import com.murat.featurephone.service.TelegramSessionPersistenceService;
import com.murat.featurephone.telegram.session.TelegramSessionDescriptor;
import com.murat.featurephone.telegram.session.TelegramSessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TelegramStartupInitializer {

    private final TelegramSessionPersistenceService sessionPersistenceService;
    private final TelegramSessionManager sessionManager;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {

        List<TelegramSessionDescriptor> descriptors =
                sessionPersistenceService.findRestorableSessions();

        log.info(
                "Starting Telegram session restoration: count={}",
                descriptors.size()
        );

        int started = 0;
        int failed = 0;

        for (TelegramSessionDescriptor descriptor : descriptors) {

            try {

                sessionManager.restoreSession(descriptor);

                started++;

            } catch (IOException | RuntimeException e) {

                failed++;

                log.error(
                        "Failed to restore Telegram session: sessionId={}",
                        descriptor.sessionId(),
                        e
                );
            }
        }

        log.info(
                "Telegram session startup completed: total={}, started={}, failed={}",
                descriptors.size(),
                started,
                failed
        );
    }
}