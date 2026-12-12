package com.murat.featurephone.telegram.session;

import com.murat.featurephone.service.TelegramSessionPersistenceService;
import com.murat.featurephone.telegram.TelegramClientFactory;
import com.murat.featurephone.telegram.TelegramTdClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Manages the lifecycle of multiple Telegram sessions, including
 * creation, restoration, registration, and graceful shutdown.

 * Thread-safe within a single application instance.
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class TelegramSessionManager {

    private final TelegramClientFactory clientFactory;
    private final TelegramSessionPersistenceService sessionPersistenceService;

    private final Map<UUID, TelegramSession> sessions =
            new ConcurrentHashMap<>();

    private final ReentrantReadWriteLock lifecycleLock =
            new ReentrantReadWriteLock(true);

    private final Lock sessionCreationLock =
            lifecycleLock.readLock();

    private final Lock shutdownLock =
            lifecycleLock.writeLock();

    private boolean shuttingDown = false;



    /**
     * Creates and starts a new Telegram session for a gateway user.
     * Uses a shared lifecycle lock to allow concurrent session creation
     * while preventing registration during manager shutdown.
     */
    public TelegramSession createSession(Long gatewayUserId)
            throws IOException {
        Objects.requireNonNull(gatewayUserId);
        sessionCreationLock.lock();
        try {

            ensureNotShuttingDown();

            UUID sessionId = UUID.randomUUID();

            sessionPersistenceService.createSession(
                    sessionId,
                    gatewayUserId
            );

            TelegramTdClient client =
                    clientFactory.createClient(sessionId);

            return registerAndStartSession(
                    sessionId,
                    gatewayUserId,
                    client
            );

        } finally {
            sessionCreationLock.unlock();
        }
    }


    /**
     * Restores a previously persisted Telegram session using its
     * existing TDLib storage directories.
     * Session restoration is prohibited once shutdown has started.
     */
    public TelegramSession restoreSession(
            TelegramSessionDescriptor descriptor
    ) throws IOException {

        Objects.requireNonNull(descriptor);

        sessionCreationLock.lock();

        try {

            ensureNotShuttingDown();

            UUID sessionId = descriptor.sessionId();

            Long gatewayUserId = descriptor.gatewayUserId();

            TelegramTdClient client =
                    clientFactory.restoreClient(sessionId);

            return registerAndStartSession(
                    sessionId,
                    gatewayUserId,
                    client
            );

        } finally {
            sessionCreationLock.unlock();
        }
    }

    /**
     * Registers a runtime session and starts its TDLib client.
     * Atomic registration prevents duplicate clients for the same session ID.
     * Must be called while holding the session creation lock.
     */
    private TelegramSession registerAndStartSession(
            UUID sessionId,
            Long gatewayUserId,
            TelegramTdClient client
    ) {

        TelegramSession session = new TelegramSession(
                sessionId,
                gatewayUserId,
                client
        );

        if (!session.startAuthorization()) {
            throw new IllegalStateException(
                    "Cannot start Telegram authorization: " + sessionId
            );
        }

        TelegramSession existing =
                sessions.putIfAbsent(sessionId, session);

        if (existing != null) {
            throw new IllegalStateException(
                    "Telegram session already exists: " + sessionId
            );
        }

        try {

            client.start();

            log.info(
                    "Telegram client started: sessionId={}, gatewayUserId={}",
                    sessionId,
                    gatewayUserId
            );

            return session;

        } catch (RuntimeException e) {

            session.failAuthorization();

            log.error(
                    "Failed to start Telegram client: sessionId={}",
                    sessionId,
                    e
            );

            throw e;
        }
    }

    /**
     * Retrieves a session belonging to the specified gateway user.
     * Rejects access if the session does not exist or belongs
     * to another user.
     */
    public TelegramSession getSession(
            UUID sessionId,
            Long gatewayUserId
    ) {

        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(gatewayUserId);

        TelegramSession session = sessions.get(sessionId);

        if (session == null
                || !session.getGatewayUserId().equals(gatewayUserId)) {

            throw new IllegalArgumentException(
                    "Telegram session not found"
            );
        }

        return session;
    }

    /**
     * Resolves a runtime session for internal Telegram events.
     * Intended for trusted internal processing, not user-facing requests.
     */
    public TelegramSession getSessionForInternalEvent(UUID sessionId) {

        Objects.requireNonNull(sessionId);

        TelegramSession session = sessions.get(sessionId);

        if (session == null) {
            throw new IllegalStateException(
                    "Telegram session not found: " + sessionId
            );
        }

        return session;
    }

    /**
     * Rejects session creation or restoration after shutdown has started.
     * Must be called while holding the lifecycle lock.
     */
    private void ensureNotShuttingDown() {

        if (shuttingDown) {
            throw new IllegalStateException(
                    "Telegram session manager is shutting down"
            );
        }
    }

    /**
     * Atomically prevents new session registration and captures
     * a snapshot of all registered sessions.
     * The exclusive lock is released before asynchronous client closing.
     */
    private List<TelegramSession> beginShutdown() {
        shutdownLock.lock();
        try {

            shuttingDown = true;

            return List.copyOf(sessions.values());

        } finally {
            shutdownLock.unlock();
        }
    }

    /**
     * Initiates asynchronous closing of a Telegram session.
     * Transitions the session to CLOSED only after TDLib confirms
     * successful client closure.
     */
    private CompletableFuture<Void> closeSession(
            TelegramSession session
    ) {

        session.startClosing();

        return session.getClient()
                .close()
                .thenRun(() -> {

                    session.completeClosing();

                    log.info(
                            "Telegram session closed: sessionId={}",
                            session.getSessionId()
                    );
                });
    }

    /**
     * Initiates session closing and logs synchronous and asynchronous failures.
     * Preserves exceptional completion without interrupting the initiation
     * of shutdown for other sessions.
     */
    private CompletableFuture<Void> closeSessionSafely(
            TelegramSession session
    ) {

        try {

            return closeSession(session)
                    .whenComplete((result, failure) -> {

                        if (failure != null) {

                            log.error(
                                    "Failed to close Telegram session: sessionId={}",
                                    session.getSessionId(),
                                    failure
                            );
                        }
                    });

        } catch (RuntimeException e) {

            log.error(
                    "Failed to initiate Telegram session closing: sessionId={}",
                    session.getSessionId(),
                    e
            );

            return CompletableFuture.failedFuture(e);
        }
    }

    /**
     * Initiates graceful shutdown of all registered Telegram sessions.
     * Starts asynchronous client closing and waits for completion
     * within a shared timeout.
     * Preserves persisted authorization data for subsequent restoration.
     */
    public void shutdown() {

        List<TelegramSession> snapshot = beginShutdown();

        log.info(
                "Starting Telegram session shutdown: count={}",
                snapshot.size()
        );

        CompletableFuture<?>[] futures = snapshot.stream()
                .map(this::closeSessionSafely)
                .toArray(CompletableFuture<?>[]::new);

        CompletableFuture<Void> allClosed =
                CompletableFuture.allOf(futures);

        try {

            allClosed.get(30, TimeUnit.SECONDS);

            log.info("All Telegram session shutdown operations completed");

        } catch (TimeoutException e) {

            log.error("Telegram session shutdown timed out", e);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            log.error("Telegram session shutdown interrupted", e);

        } catch (ExecutionException e) {

            log.error(
                    "One or more Telegram sessions failed to close",
                    e.getCause()
            );
        }
    }

    /**
     * Returns a snapshot of sessions owned by the specified gateway user.
     */
    public List<TelegramSession> getUserSessions(Long gatewayUserId) {
        Objects.requireNonNull(gatewayUserId);

        return sessions.values().stream()
                .filter(session -> session.getGatewayUserId()
                        .equals(gatewayUserId))
                .toList();
    }
}