package com.murat.featurephone.telegram;

import com.murat.featurephone.persistence.entity.TelegramChatEntity;
import com.murat.featurephone.service.TelegramChatService;
import com.murat.featurephone.telegram.session.TelegramSession;
import com.murat.featurephone.telegram.session.TelegramSessionState;
import com.murat.featurephone.telegram.session.TelegramSessionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.drinkless.tdlib.TdApi;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramChatSyncService {

    private final TelegramChatService telegramChatService;
    private final TelegramMessageSyncService telegramMessageSyncService;

    public void syncChats(TelegramSession session) throws Exception {

        TelegramSessionState state = session.getState();

        if (state.status() != TelegramSessionStatus.AUTHORIZED) {
            throw new IllegalStateException(
                    "Telegram session is not authorized: "
                            + session.getSessionId()
            );
        }

        if (!session.tryStartSync()) {

            log.info(
                    "Telegram synchronization already running: sessionId={}",
                    session.getSessionId()
            );

            return;
        }

        try {

            TelegramTdClient client = session.getClient();

            Long internalAccountId = state.internalAccountId();

            Set<Long> mainChatIds = syncChatList(
                    client,
                    internalAccountId,
                    new TdApi.ChatListMain(),
                    false
            );

            Set<Long> archivedChatIds = syncChatList(
                    client,
                    internalAccountId,
                    new TdApi.ChatListArchive(),
                    true
            );

            Set<Long> actualChatIds = new HashSet<>(mainChatIds);

            actualChatIds.addAll(archivedChatIds);

            int deactivatedChatCount =
                    telegramChatService.deactivateMissingChats(
                            internalAccountId,
                            actualChatIds
                    );

            log.info(
                    "Telegram synchronization completed: sessionId={}, accountId={}, main={}, archive={}, total={}, deactivated={}",
                    session.getSessionId(),
                    internalAccountId,
                    mainChatIds.size(),
                    archivedChatIds.size(),
                    actualChatIds.size(),
                    deactivatedChatCount
            );

        } finally {
            session.finishSync();
        }
    }

    private void loadAllChats(
            TelegramTdClient client,
            TdApi.ChatList chatList
    ) throws Exception {

        int maxBatches = 1000;

        for (int batch = 0; batch < maxBatches; batch++) {

            boolean hasMore = client
                    .loadChats(chatList, 100)
                    .get(30, TimeUnit.SECONDS);

            if (!hasMore) {
                return;
            }
        }

        throw new IllegalStateException(
                "Telegram chat loading exceeded maximum batches"
        );
    }

    private Set<Long> syncChatList(
            TelegramTdClient client,
            Long internalAccountId,
            TdApi.ChatList chatList,
            boolean archived
    ) throws Exception {

        loadAllChats(client, chatList);

        long[] chatIds = client
                .getChatIds(chatList, 100_000)
                .get(30, TimeUnit.SECONDS);

        if (chatIds.length >= 100_000) {

            throw new IllegalStateException(
                    "Telegram chat list reached the configured limit. "
                            + "Reconciliation aborted."
            );
        }

        Set<Long> actualChatIds = new HashSet<>();

        for (long telegramChatId : chatIds) {

            TdApi.Chat chat = client
                    .getChat(telegramChatId)
                    .get(10, TimeUnit.SECONDS);

            TelegramChatEntity savedChat =
                    telegramChatService.upsert(
                            internalAccountId,
                            chat.id,
                            chat.title,
                            chat.type.getClass().getSimpleName(),
                            chat.unreadCount,
                            archived
                    );

            actualChatIds.add(telegramChatId);

            try {

                telegramMessageSyncService.syncMessages(
                        client,
                        savedChat
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
                throw e;

            } catch (Exception e) {

                log.error(
                        "Failed to synchronize messages: accountId={}, telegramChatId={}",
                        internalAccountId,
                        telegramChatId,
                        e
                );
            }
        }

        log.info(
                "Telegram chat list synchronized: accountId={}, archived={}, count={}",
                internalAccountId,
                archived,
                chatIds.length
        );

        return actualChatIds;
    }
}