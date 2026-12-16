package com.murat.featurephone.telegram;

import lombok.extern.slf4j.Slf4j;
import org.drinkless.tdlib.Client;
import org.drinkless.tdlib.TdApi;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Wraps a native TDLib client and provides asynchronous access
 * to Telegram operations through CompletableFuture.
 *
 * Publishes incoming Telegram updates as application events
 * associated with a specific session ID.
 */
@Slf4j
public class TelegramTdClient {
    private final CompletableFuture<Client> clientFuture = new CompletableFuture<>();
    private final TelegramProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private volatile boolean authorized = false;
    private final UUID sessionId;
    private final Path databaseDirectory;
    private final Path filesDirectory;

    private final CompletableFuture<Void> closedFuture =
            new CompletableFuture<>();

    private final AtomicBoolean closeRequested =
            new AtomicBoolean(false);

    private final AtomicBoolean started = new AtomicBoolean(false);
    private volatile TelegramAuthorizationStage authorizationStage =
            TelegramAuthorizationStage.INITIALIZING;


    public TelegramTdClient(
            TelegramProperties properties,
            ApplicationEventPublisher eventPublisher,
            UUID sessionId,
            Path databaseDirectory,
            Path filesDirectory
    ) {
        this.properties = Objects.requireNonNull(properties);
        this.eventPublisher = Objects.requireNonNull(eventPublisher);
        this.sessionId = Objects.requireNonNull(sessionId);
        this.databaseDirectory = Objects.requireNonNull(databaseDirectory);
        this.filesDirectory = Objects.requireNonNull(filesDirectory);
    }

    /**
     * Returns the latest authorization stage reported by TDLib.
     */

    public TelegramAuthorizationStage getAuthorizationStage() {
        return authorizationStage;
    }

    public void start() {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException(
                    "TDLib client has already been started"
            );
        }

        try {
            Client.execute(new TdApi.SetLogVerbosityLevel(1));

            Client nativeClient = Client.create(
                    this::handleUpdate,
                    null,
                    null
            );

            clientFuture.complete(nativeClient);

        } catch (Client.ExecutionException | LinkageError e) {
            IllegalStateException failure = new IllegalStateException(
                    "Failed to initialize TDLib client: " + sessionId,
                    e
            );

            clientFuture.completeExceptionally(failure);
            throw failure;

        } catch (RuntimeException e) {
            clientFuture.completeExceptionally(e);
            throw e;
        }
    }

    private Client getClient() {

        if (!clientFuture.isDone()) {
            throw new IllegalStateException(
                    "TDLib client is not initialized: " + sessionId
            );
        }

        return clientFuture.join();
    }




    /**
     * Routes incoming TDLib updates to the corresponding
     * application event or authorization state handler.
     */
    private void handleUpdate(TdApi.Object object) {

        if (object instanceof TdApi.UpdateNewMessage update) {

            log.debug(
                    "New Telegram message received: chatId={}, messageId={}",
                    update.message.chatId,
                    update.message.id
            );

            eventPublisher.publishEvent(
                    new TelegramNewMessageEvent(sessionId, update.message)
            );

            return;
        }

        if (object instanceof TdApi.UpdateAuthorizationState update) {
            handleAuthorizationState(update.authorizationState);
        }
    }



    private void sendTdLibParameters() {

        TdApi.SetTdlibParameters request =
                new TdApi.SetTdlibParameters();

        request.databaseDirectory =
                databaseDirectory.toString();

        request.filesDirectory =
                filesDirectory.toString();

        request.useMessageDatabase = true;
        request.useSecretChats = false;
        request.apiId = properties.apiId();
        request.apiHash = properties.apiHash();
        request.systemLanguageCode =
                properties.systemLanguageCode();
        request.deviceModel =
                properties.deviceModel();
        request.applicationVersion =
                properties.applicationVersion();
        clientFuture.thenAccept(nativeClient -> {
            nativeClient.send(request, result -> {
                if (result instanceof TdApi.Error error) {
                    log.error(
                            "TDLib initialization failed: sessionId={}, code={}",
                            sessionId,
                            error.code
                    );
                }
            });
        });
    }

    /**
     * Submits a phone number when TDLib is awaiting
     * phone number authentication.
     */
    public CompletableFuture<Void> setPhoneNumber(String phoneNumber) {

        requireAuthorizationStage(
                TelegramAuthorizationStage.WAIT_PHONE_NUMBER
        );

        TdApi.SetAuthenticationPhoneNumber request =
                new TdApi.SetAuthenticationPhoneNumber();

        request.phoneNumber = phoneNumber;

        return sendAuthorizationRequest(request);
    }

    public CompletableFuture<TdApi.User> getMe(){

        CompletableFuture<TdApi.User> future = new CompletableFuture<>();

        getClient().send(new TdApi.GetMe(), result ->{
            if(result instanceof TdApi.User user){
                future.complete(user);
                return;
            }

            if (result instanceof TdApi.Error error) {
                future.completeExceptionally(
                        new RuntimeException(
                        "TDLib error" + error.code + ": " + error.message
                        )
                );
                return;
            }
            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "
                            + result.getClass().getSimpleName()
                    )
            );
        });
        return future;
    }

    /**
     * Submits a Telegram verification code.
     */
    public CompletableFuture<Void> checkCode(String code) {
        requireAuthorizationStage(
                TelegramAuthorizationStage.WAIT_CODE
        );
        TdApi.CheckAuthenticationCode request =
                new TdApi.CheckAuthenticationCode();
        request.code = code;
        return sendAuthorizationRequest(request);
    }

    /**
     * Submits the Telegram two-factor authentication password.
     */
    public CompletableFuture<Void> checkPassword(String password) {
        requireAuthorizationStage(
                TelegramAuthorizationStage.WAIT_PASSWORD
        );
        TdApi.CheckAuthenticationPassword request =
                new TdApi.CheckAuthenticationPassword();
        request.password = password;
        return sendAuthorizationRequest(request);
    }

    public CompletableFuture<long[]> getChatIds(
            TdApi.ChatList chatList,
            int limit
    ){
        CompletableFuture<long[]> future = new CompletableFuture<>();

        TdApi.GetChats request = new TdApi.GetChats();

        request.chatList = chatList;
        request.limit = limit;
        log.info(
                "TDLib GetChats request: list={}, limit={}",
                request.chatList.getClass().getSimpleName(),
                request.limit
        );

        getClient().send(request,result ->{
            if(result instanceof TdApi.Chats chats ){
                future.complete(chats.chatIds);
                return;
            }
            if(result instanceof TdApi.Error error){
                future.completeExceptionally(
                        new RuntimeException(
                                "TDLib error" + error.code + ": " + error.message
                        )
                );
                return;
            }
            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "
                            + result.getClass().getSimpleName()
                    )
            );
        });

        return future;
    }

    public CompletableFuture<long[]> getChatIds() {
        return getChatIds(new TdApi.ChatListMain(), 10);
    }

    public CompletableFuture<Boolean> loadChats(
            TdApi.ChatList chatList,
            int limit
    ) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        TdApi.LoadChats request = new TdApi.LoadChats();
        request.chatList = chatList;
        request.limit = limit;
        getClient().send(request, result -> {

            if (result instanceof TdApi.Ok) {
                future.complete(true);
                return;
            }

            if (result instanceof TdApi.Error error) {

                if (error.code == 404) {
                    future.complete(false);
                    return;
                }

                future.completeExceptionally(
                        new RuntimeException(
                                "TDLib LoadChats error "
                                        + error.code + ": "
                                        + error.message
                        )
                );
                return;
            }
            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "
                                    + result.getClass().getSimpleName()
                    )
            );
        });

        return future;
    }





    public CompletableFuture<TdApi.Chat> getChat(long chatId){
        CompletableFuture<TdApi.Chat> future = new CompletableFuture<>();

        getClient().send(new TdApi.GetChat(chatId), result ->{
            if(result instanceof TdApi.Chat chat){
                future.complete(chat);
                return;
            }

            if (result instanceof TdApi.Error error) {
                future.completeExceptionally(
                        new RuntimeException(
                                "TDLib error" + error.code + ": " + error.message
                        )
                );
                return;
            }
            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "+
                                    result.getClass().getSimpleName()
                    )
            );
        });
        return future;
    }

    public CompletableFuture<TdApi.Messages> getChatHistory(
            long chatId,
            int limit
    ){
        CompletableFuture<TdApi.Messages> future = new CompletableFuture<>();

        TdApi.GetChatHistory request = new TdApi.GetChatHistory();

        request.chatId = chatId;
        request.fromMessageId = 0;
        request.limit = limit;
        request.onlyLocal = false;

        getClient().send(request, result-> {
            if(result instanceof TdApi.Messages messages){
                future.complete(messages);
                return;
            }

            if (result instanceof TdApi.Error error) {
                future.completeExceptionally(
                        new RuntimeException(
                                "TDLib error" + error.code + ": " + error.message
                        )
                );
                return;
            }
            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "
                            + result.getClass().getSimpleName()
                    )
            );
        });
        return future;
    }

    public CompletableFuture<TdApi.Message> sendMessage(
            long chatId,
            String text
    ){
        CompletableFuture<TdApi.Message> future = new CompletableFuture<>();

        TdApi.InputMessageText inputMessageText = new TdApi.InputMessageText();

        inputMessageText.text = new TdApi.FormattedText(
                text, new TdApi.TextEntity[0]
        );

        TdApi.SendMessage request = new TdApi.SendMessage();

        request.chatId = chatId;

        request.inputMessageContent = inputMessageText;

        getClient().send(request, result -> {
            if(result instanceof TdApi.Message message){
                future.complete(message);

                return;
            }

            if (result instanceof TdApi.Error error) {
                future.completeExceptionally(
                        new RuntimeException(
                                "TDLib error" + error.code + ": " + error.message
                        )
                );
                return;
            }

            future.completeExceptionally(
                    new IllegalStateException(
                            "Unexpected TDLib response: "
                            + result.getClass().getSimpleName()
                    )
            );
        });

        return future;
    }

    public boolean isAuthorized() {
        return authorized;
    }

    public CompletableFuture<Void> close() {
        if (closedFuture.isDone()) {
            return closedFuture;
        }

        if (!closeRequested.compareAndSet(false, true)) {
            return closedFuture;
        }

        clientFuture.whenComplete((nativeClient, failure) -> {

            if (failure != null) {
                closedFuture.completeExceptionally(failure);
                return;
            }

            try {

                nativeClient.send(new TdApi.Close(), result -> {

                    if (result instanceof TdApi.Error error) {

                        closedFuture.completeExceptionally(
                                new IllegalStateException(
                                        "TDLib close failed: " + error.code
                                )
                        );
                    }
                });

            } catch (RuntimeException e) {
                closedFuture.completeExceptionally(e);
            }
        });

        return closedFuture;
    }

    /**
     * Updates the authorization stage and handles TDLib
     * authorization lifecycle events.
     */
    private void handleAuthorizationState(
            TdApi.AuthorizationState authorizationState
    ) {
        switch (authorizationState) {

            case TdApi.AuthorizationStateWaitTdlibParameters ignored -> {
                authorizationStage =
                        TelegramAuthorizationStage.INITIALIZING;

                sendTdLibParameters();
            }

            case TdApi.AuthorizationStateWaitPhoneNumber ignored ->
                    authorizationStage =
                            TelegramAuthorizationStage.WAIT_PHONE_NUMBER;

            case TdApi.AuthorizationStateWaitCode ignored ->
                    authorizationStage =
                            TelegramAuthorizationStage.WAIT_CODE;

            case TdApi.AuthorizationStateWaitPassword ignored ->
                    authorizationStage =
                            TelegramAuthorizationStage.WAIT_PASSWORD;

            case TdApi.AuthorizationStateReady ignored -> {
                authorizationStage =
                        TelegramAuthorizationStage.READY;

                authorized = true;

                eventPublisher.publishEvent(
                        new TelegramAuthorizedEvent(sessionId)
                );
            }

            case TdApi.AuthorizationStateLoggingOut ignored -> {
                authorizationStage =
                        TelegramAuthorizationStage.LOGGING_OUT;

                authorized = false;
            }

            case TdApi.AuthorizationStateClosing ignored -> {
                authorizationStage =
                        TelegramAuthorizationStage.CLOSING;

                authorized = false;
            }

            case TdApi.AuthorizationStateClosed ignored -> {
                authorizationStage =
                        TelegramAuthorizationStage.CLOSED;

                authorized = false;

                closedFuture.complete(null);
            }

            default -> {
                authorizationStage =
                        TelegramAuthorizationStage.UNSUPPORTED;

                authorized = false;

                log.warn(
                        "Unsupported Telegram authorization state: sessionId={}, state={}",
                        sessionId,
                        authorizationState.getClass().getSimpleName()
                );
            }
        }

        log.info(
                "Telegram authorization stage changed: sessionId={}, stage={}",
                sessionId,
                authorizationStage
        );
    }
    /**
     * Sends a TDLib authorization request and completes the future
     * when TDLib accepts or rejects the operation.
     */
    private CompletableFuture<Void> sendAuthorizationRequest(
            TdApi.Function<TdApi.Ok> request
    ) {
        CompletableFuture<Void> future = new CompletableFuture<>();

        try {
            getClient().send(request, result -> {

                if (result instanceof TdApi.Ok) {
                    future.complete(null);

                } else if (result instanceof TdApi.Error error) {
                    future.completeExceptionally(
                            new IllegalStateException(
                                    "Telegram authorization failed: "
                                            + error.code
                                            + " "
                                            + error.message
                            )
                    );

                } else {
                    future.completeExceptionally(
                            new IllegalStateException(
                                    "Unexpected TDLib authorization response"
                            )
                    );
                }
            });

        } catch (RuntimeException e) {
            future.completeExceptionally(e);
        }

        return future;
    }

    /**
     * Verifies that TDLib is currently awaiting the specified
     * authorization operation.
     */
    private void requireAuthorizationStage(
            TelegramAuthorizationStage expectedStage
    ) {
        TelegramAuthorizationStage currentStage = authorizationStage;

        if (currentStage != expectedStage) {
            throw new IllegalStateException(
                    "Unexpected Telegram authorization stage: expected="
                            + expectedStage
                            + ", actual="
                            + currentStage
            );
        }
    }


    }





