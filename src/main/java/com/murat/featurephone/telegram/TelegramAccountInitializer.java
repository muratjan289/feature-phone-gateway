package com.murat.featurephone.telegram;

import com.murat.featurephone.service.TelegramSessionPersistenceService;
import com.murat.featurephone.telegram.session.TelegramSession;
import com.murat.featurephone.telegram.session.TelegramSessionManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.drinkless.tdlib.TdApi;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramAccountInitializer {

    private final TelegramSessionPersistenceService sessionPersistenceService;
    private final TelegramSessionManager sessionManager;
    private final TelegramChatSyncService telegramChatSyncService;

    @Async("telegramUpdateExecutor")
    @EventListener
    public void onTelegramAuthorized(TelegramAuthorizedEvent event) {

        TelegramSession session =
                sessionManager.getSessionForInternalEvent(
                        event.sessionId()
                );

        if (!session.startInitialization()) {
            return;
        }

        try {
            TdApi.User telegramUser = session.getClient()
                    .getMe()
                    .get(10, TimeUnit.SECONDS);

            Long internalAccountId =
                    sessionPersistenceService.bindTelegramAccount(
                            session.getSessionId(),
                            session.getGatewayUserId(),
                            telegramUser.id
                    );


            if (!session.completeAuthorization(internalAccountId)) {

                log.warn(
                        "Cannot complete Telegram authorization: sessionId={}",
                        session.getSessionId()
                );

                return;
            }

            log.info(
                    "Telegram account linked: sessionId={}, gatewayUserId={}, internalAccountId={}",
                    session.getSessionId(),
                    session.getGatewayUserId(),
                    internalAccountId
            );

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();
            session.failAuthorization();

            log.error(
                    "Telegram account initialization interrupted: sessionId={}",
                    session.getSessionId(),
                    e
            );

            return;

        } catch (Exception e) {

            session.failAuthorization();

            log.error(
                    "Telegram account initialization failed: sessionId={}",
                    session.getSessionId(),
                    e
            );

            return;
        }

        try {
            telegramChatSyncService.syncChats(session);
        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error(
                    "Telegram chat synchronization interrupted: sessionId={}",
                    session.getSessionId(),
                    e
            );

        } catch (Exception e) {

            log.error(
                    "Telegram chat synchronization failed: sessionId={}",
                    session.getSessionId(),
                    e
            );
        }
    }
}