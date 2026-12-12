package com.murat.featurephone.telegram.session;

import com.murat.featurephone.telegram.TelegramTdClient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;


/**
 * Represents a single runtime Telegram session.
 *
 * Maintains atomic lifecycle state transitions and coordinates
 * concurrent synchronization operations.
 */
@Getter
public class TelegramSession {

    private final UUID sessionId;
    private final Long gatewayUserId;
    private final Instant createdAt;
    private final TelegramTdClient client;

    @Getter(AccessLevel.NONE)
    private final AtomicBoolean syncInProgress =
            new AtomicBoolean(false);

    private final AtomicReference<TelegramSessionState> state =
            new AtomicReference<>(
                    new TelegramSessionState(
                            TelegramSessionStatus.CREATED,
                            null
                    )
            );

    public TelegramSession(
            UUID sessionId,
            Long gatewayUserId,
            TelegramTdClient client
    ) {
        this.sessionId = Objects.requireNonNull(sessionId);
        this.gatewayUserId = Objects.requireNonNull(gatewayUserId);
        this.client = Objects.requireNonNull(client);
        this.createdAt = Instant.now();
    }
    /**
     * Returns an immutable snapshot of the current session state
     * without exposing the underlying atomic reference.
     */
    public TelegramSessionState getState() {
        return state.get();
    }

    public TelegramSessionStatus getStatus() {
        return state.get().status();
    }

    public Long getInternalAccountId() {
        return state.get().internalAccountId();
    }
    /**
     * Atomically transitions the session from CREATED to AUTHORIZING.
     */
    public boolean startAuthorization() {

        TelegramSessionState current = state.get();

        if (current.status() != TelegramSessionStatus.CREATED) {
            return false;
        }

        TelegramSessionState next = new TelegramSessionState(
                TelegramSessionStatus.AUTHORIZING,
                null
        );

        return state.compareAndSet(current, next);
    }
    /**
     * Atomically claims the account initialization operation.
     * Prevents duplicate initialization by concurrent authorization events.
     */
    public boolean startInitialization() {

        TelegramSessionState current = state.get();

        if (current.status() != TelegramSessionStatus.AUTHORIZING) {
            return false;
        }

        return state.compareAndSet(
                current,
                new TelegramSessionState(
                        TelegramSessionStatus.INITIALIZING,
                        null
                )
        );
    }

    /**
     * Marks the session as authorized after successful account initialization
     * and associates it with the internal Telegram account ID.
     */
    public boolean completeAuthorization(Long internalAccountId) {

        Objects.requireNonNull(internalAccountId);

        TelegramSessionState current = state.get();

        if (current.status() != TelegramSessionStatus.INITIALIZING) {
            return false;
        }

        return state.compareAndSet(
                current,
                new TelegramSessionState(
                        TelegramSessionStatus.AUTHORIZED,
                        internalAccountId
                )
        );
    }
    /**
     * Transitions an authorizing or initializing session to FAILED.
     * Does not override closing or successfully authorized states.
     */
    public boolean failAuthorization() {

        TelegramSessionState current = state.get();

        if (current.status() != TelegramSessionStatus.AUTHORIZING
                && current.status() != TelegramSessionStatus.INITIALIZING) {

            return false;
        }

        return state.compareAndSet(
                current,
                new TelegramSessionState(
                        TelegramSessionStatus.FAILED,
                        null
                )
        );
    }
    /**
     * Atomically transitions the session to CLOSING.
     * Retries the CAS operation if another thread changes the session state.
     * Preserves the associated internal account ID.
     */
    public boolean startClosing() {

        while (true) {
            TelegramSessionState current = state.get();
            if (current.status() == TelegramSessionStatus.CLOSING
                    || current.status() == TelegramSessionStatus.CLOSED) {

                return false;
            }

            TelegramSessionState next = new TelegramSessionState(
                    TelegramSessionStatus.CLOSING,
                    current.internalAccountId()
            );

            if (state.compareAndSet(current, next)) {
                return true;
            }
        }
    }
    /**
     * Atomically transitions the session from CLOSING to CLOSED.
     * Must only be invoked after confirmed TDLib client closure.
     */
    public boolean completeClosing() {

        TelegramSessionState current = state.get();

        if (current.status() != TelegramSessionStatus.CLOSING) {
            return false;
        }

        return state.compareAndSet(
                current,
                new TelegramSessionState(
                        TelegramSessionStatus.CLOSED,
                        current.internalAccountId()
                )
        );
    }

    /**
     * Attempts to acquire exclusive synchronization ownership
     * for this session.
     *
     * @return true if synchronization was successfully acquired
     */
    public boolean tryStartSync() {
        return syncInProgress.compareAndSet(false, true);
    }

    /**
     * Releases synchronization ownership.
     * Must be called in a finally block by the thread that
     * successfully acquired synchronization.
     */
    public void finishSync() {
        syncInProgress.set(false);
    }



}