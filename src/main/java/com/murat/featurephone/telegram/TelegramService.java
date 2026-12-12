package com.murat.featurephone.telegram;

import com.murat.featurephone.phone.PhoneTextRenderer;
import com.murat.featurephone.telegram.dto.TelegramSessionDto;
import com.murat.featurephone.telegram.session.TelegramSessionManager;
import lombok.RequiredArgsConstructor;
import org.drinkless.tdlib.TdApi;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import com.murat.featurephone.telegram.session.TelegramSession;
import com.murat.featurephone.telegram.session.TelegramSessionStatus;

import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.CompletableFuture;
import java.io.IOException;

@Service
@RequiredArgsConstructor
public class TelegramService {

    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final int LIMIT_MESSAGES_IN_CHAT = 20;
    private static final int REQUEST_TIMEOUT_SECONDS = 5;

    private final TelegramSessionManager telegramSessionManager;
    private final PhoneTextRenderer phoneTextRenderer;


    /**
     * Loads Telegram chats for an authorized session owned
     * by the specified gateway user.
     */
    public List<TelegramChatDto> getChats(
            UUID sessionId,
            Long gatewayUserId
    ) {
        TelegramSession session = requireAuthorizedSession(
                sessionId,
                gatewayUserId
        );

        TelegramTdClient client = session.getClient();

        try {
            long[] chatIds = client.getChatIds()
                    .get(5, TimeUnit.SECONDS);

            List<TelegramChatDto> chats = new ArrayList<>();

            for (long chatId : chatIds) {
                TdApi.Chat chat = client.getChat(chatId)
                        .get(5, TimeUnit.SECONDS);

                TelegramChatDto chatDto = new TelegramChatDto(
                        chat.id,
                        phoneTextRenderer.render(chat.title),
                        ""
                );

                chats.add(chatDto);
            }

            return chats;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Telegram chat loading was interrupted",
                    e
            );

        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException(
                    "Failed to load Telegram chats",
                    e
            );
        }
    }
    /**
     * Returns the latest TDLib authorization stage
     * for a session owned by the specified gateway user.
     */
    public TelegramAuthorizationStage getAuthorizationStage(
            UUID sessionId,
            Long gatewayUserId
    ) {
        TelegramSession session = telegramSessionManager.getSession(
                sessionId,
                gatewayUserId
        );

        return session.getClient().getAuthorizationStage();
    }


    /**
     * Loads a Telegram chat using an authorized session
     * owned by the specified gateway user.
     */
    public TelegramChatDto getChatById(
            UUID sessionId,
            Long gatewayUserId,
            long chatId
    ) {
        TelegramSession session = requireAuthorizedSession(
                sessionId,
                gatewayUserId
        );

        TdApi.Chat chat = awaitResult(
                session.getClient().getChat(chatId),
                "Loading Telegram chat: " + chatId
        );

        return new TelegramChatDto(
                chat.id,
                phoneTextRenderer.render(chat.title),
                ""
        );
    }

    /**
     * Loads recent text messages from a Telegram chat
     * and returns them in chronological order.
     */
    public List<TelegramMessageDto> getMessagesByChatId(
            UUID sessionId,
            Long gatewayUserId,
            long chatId
    ) {
        TelegramSession session = requireAuthorizedSession(
                sessionId,
                gatewayUserId
        );

        TdApi.Messages history = awaitResult(
                session.getClient().getChatHistory(
                        chatId,
                        LIMIT_MESSAGES_IN_CHAT
                ),
                "Loading Telegram messages: " + chatId
        );

        List<TelegramMessageDto> result = new ArrayList<>();

        for (TdApi.Message message : history.messages) {

            if (message.content instanceof TdApi.MessageText messageText) {

                TelegramMessageDto messageDto = new TelegramMessageDto(
                        message.id,
                        message.chatId,
                        message.isOutgoing ? "Me" : "Telegram",
                        phoneTextRenderer.render(messageText.text.text),
                        message.isOutgoing
                );

                result.add(messageDto);
            }
        }

        return result.reversed();
    }

    /**
     * Validates and submits a text message through an authorized
     * Telegram session owned by the specified gateway user.
     */
    public void sendMessage(
            UUID sessionId,
            Long gatewayUserId,
            long chatId,
            String text
    ) {
        TelegramSession session = requireAuthorizedSession(
                sessionId,
                gatewayUserId
        );

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException(
                    "Message must not be null or empty"
            );
        }

        String normalizedText = text.trim();

        if (normalizedText.length() > MAX_MESSAGE_LENGTH) {
            throw new IllegalArgumentException(
                    "Message is too long"
            );
        }

        awaitResult(
                session.getClient().sendMessage(
                        chatId,
                        normalizedText
                ),
                "Submitting Telegram message"
        );
    }

    public TdApi.User getMe(UUID sessionId, Long gatewayUserId) {

        TelegramSession session = requireAuthorizedSession(
                sessionId, gatewayUserId
        );
        return awaitResult(session.getClient().getMe(),
                "Loading Telegram user: " + sessionId);


    }
    /**
     * Resolves a session owned by the specified gateway user
     * and verifies that it is fully authorized.
     *
     * @throws IllegalStateException if the session is not authorized
     */
    private TelegramSession requireAuthorizedSession(
            UUID sessionId,
            Long gatewayUserId
    ) {
        TelegramSession session = telegramSessionManager.getSession(
                sessionId,
                gatewayUserId
        );

        if (session.getStatus() != TelegramSessionStatus.AUTHORIZED) {
            throw new IllegalStateException(
                    "Telegram session is not authorized: " + sessionId
            );
        }

        return session;
    }

    /**
     * Creates a new Telegram authorization session
     * for the specified gateway user.
     *
     * @return the identifier of the newly created session
     */
    public UUID createSession(Long gatewayUserId) {

        try {
            TelegramSession session =
                    telegramSessionManager.createSession(gatewayUserId);

            return session.getSessionId();

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to prepare Telegram session storage", e
            );
        }
    }
    /**
     * Submits a phone number for an ongoing Telegram authorization.
     */
    public void submitPhoneNumber(
            UUID sessionId,
            Long gatewayUserId,
            String phoneNumber
    ) {
        TelegramSession session = requireAuthorizingSession(
                sessionId,
                gatewayUserId
        );

        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Phone number must not be empty"
            );
        }

        session.getClient().setPhoneNumber(phoneNumber.trim());
    }

    /**
     * Submits a verification code for an ongoing
     * Telegram authorization.
     */
    public void submitCode(
            UUID sessionId,
            Long gatewayUserId,
            String code
    ) {
        TelegramSession session = requireAuthorizingSession(
                sessionId,
                gatewayUserId
        );

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException(
                    "Verification code must not be empty"
            );
        }

        session.getClient().checkCode(code.trim());
    }

    /**
     * Submits a two-factor authentication password for
     * an ongoing Telegram authorization session.
     */
    public void submitPassword(
            UUID sessionId,
            Long gatewayUserId,
            String password
    ) {
        TelegramSession session = requireAuthorizingSession(
                sessionId,
                gatewayUserId
        );

        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException(
                    "Password must not be empty"
            );
        }

        awaitResult(
                session.getClient().checkPassword(password),
                "Submitting Telegram password"
        );
    }

    /**
     * Returns the current lifecycle status of a session
     * owned by the specified gateway user.
     */
    public TelegramSessionStatus getSessionStatus(
            UUID sessionId,
            Long gatewayUserId
    ) {
        return telegramSessionManager
                .getSession(sessionId, gatewayUserId)
                .getStatus();
    }
    /**
     * Resolves a session owned by the specified gateway user
     * that is currently undergoing Telegram authorization.
     */
    private TelegramSession requireAuthorizingSession(
            UUID sessionId,
            Long gatewayUserId
    ) {
        TelegramSession session = telegramSessionManager.getSession(
                sessionId,
                gatewayUserId
        );

        if (session.getStatus() != TelegramSessionStatus.AUTHORIZING) {
            throw new IllegalStateException(
                    "Telegram session is not awaiting authorization: "
                            + sessionId
            );
        }

        return session;
    }

    /**
     * Waits for an asynchronous Telegram operation within the configured
     * timeout and preserves the thread interruption status.
     *
     * A timeout does not cancel the underlying TDLib operation.
     */
    private <T> T awaitResult(
            CompletableFuture<T> future,
            String operation
    ) {
        try {
            return future.get(
                    REQUEST_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            );

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    operation + " was interrupted", e
            );

        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException(
                    operation + " failed", e
            );
        }
    }
    /**
     * Returns Telegram session summaries for the specified gateway user.
     */
    public List<TelegramSessionDto> getUserSessions(Long gatewayUserId) {
        return telegramSessionManager.getUserSessions(gatewayUserId)
                .stream()
                .map(session -> new TelegramSessionDto(
                        session.getSessionId(),
                        session.getStatus()
                ))
                .toList();
    }



}
