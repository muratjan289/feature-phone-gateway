package com.murat.featurephone.repository;

import com.murat.featurephone.persistence.entity.GatewayUserEntity;
import com.murat.featurephone.persistence.entity.TelegramAccountEntity;
import com.murat.featurephone.persistence.entity.TelegramChatEntity;
import com.murat.featurephone.persistence.entity.TelegramMessageEntity;
import com.murat.featurephone.persistence.repository.GatewayUserRepository;
import com.murat.featurephone.persistence.repository.TelegramAccountRepository;
import com.murat.featurephone.persistence.repository.TelegramChatRepository;
import com.murat.featurephone.persistence.repository.TelegramMessageRepository;
import com.murat.featurephone.service.TelegramMessageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "telegram.api-id=12345",
        "telegram.api-hash=test-api-hash",
        "spring.jpa.hibernate.ddl-auto=validate"
})@Testcontainers
@Import(TelegramMessageService.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class TelegramMessageRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17");

    @Autowired
    private TelegramMessageRepository telegramMessageRepository;

    @Autowired
    private GatewayUserRepository gatewayUserRepository;

    @Autowired
    private TelegramAccountRepository telegramAccountRepository;

    @Autowired
    private TelegramChatRepository telegramChatRepository;

    @Autowired
    private TelegramMessageService telegramMessageService;

    private Long internalChatId;

    @BeforeEach
    void setUp() {

        GatewayUserEntity user = new GatewayUserEntity();
        user.setUsername("test-user");

        user = gatewayUserRepository.save(user);

        TelegramAccountEntity account = new TelegramAccountEntity();
        account.setUser(user);
        account.setTelegramUserId(10001L);

        account = telegramAccountRepository.save(account);

        TelegramChatEntity chat = new TelegramChatEntity();
        chat.setTelegramAccount(account);
        chat.setTelegramChatId(20001L);
        chat.setTitle("Test Chat");
        chat.setType("ChatTypePrivate");
        chat.setUnreadCount(0);
        chat.setArchived(false);
        chat.setActive(true);

        chat = telegramChatRepository.save(chat);

        internalChatId = chat.getId();
    }

    @AfterEach
    void tearDown() {
        telegramMessageRepository.deleteAllInBatch();
        telegramChatRepository.deleteAllInBatch();
        telegramAccountRepository.deleteAllInBatch();
        gatewayUserRepository.deleteAllInBatch();
    }

    @Test
    void shouldStartPostgresContainer(){
        assertThat(postgres.isRunning()).isTrue();
        assertThat(telegramMessageRepository).isNotNull();
    }

    @Test
    void shouldInsertNewMessage() {


        Long telegramMessageId = 30001L;
        Long senderId = 10001L;
        String text = "Hello from integration test";
        LocalDateTime sentAt = LocalDateTime.of(
                2026, 12, 1, 12, 0
        );

        telegramMessageService.saveOrUpdate(
                internalChatId,
                telegramMessageId,
                senderId,
                text,
                false,
                sentAt,
                "MessageText"
        );

        TelegramMessageEntity savedMessage =
                telegramMessageRepository
                        .findByChatIdAndTelegramMessageId(
                                internalChatId,
                                telegramMessageId
                        )
                        .orElseThrow();

        assertThat(savedMessage.getId()).isNotNull();
        assertThat(savedMessage.getTelegramMessageId()).isEqualTo(telegramMessageId);
        assertThat(savedMessage.getSenderId()).isEqualTo(senderId);
        assertThat(savedMessage.getText()).isEqualTo(text);
        assertThat(savedMessage.getOutgoing()).isFalse();
        assertThat(savedMessage.getSentAt()).isEqualTo(sentAt);
        assertThat(savedMessage.getContentType()).isEqualTo("MessageText");
        assertThat(savedMessage.getCreatedAt()).isNotNull();

        assertThat(telegramMessageRepository.count()).isEqualTo(1L);
    }

    @Test
    void shouldUpdateExistingMessage() {

        Long telegramMessageId = 30001L;
        Long senderId = 10001L;

        LocalDateTime sentAt = LocalDateTime.of(
                2026, 12, 1, 12, 0
        );

        telegramMessageService.saveOrUpdate(
                internalChatId,
                telegramMessageId,
                senderId,
                "Original message",
                false,
                sentAt,
                "MessageText"
        );

        TelegramMessageEntity originalMessage =
                telegramMessageRepository
                        .findByChatIdAndTelegramMessageId(
                                internalChatId,
                                telegramMessageId
                        )
                        .orElseThrow();


        telegramMessageService.saveOrUpdate(
                internalChatId,
                telegramMessageId,
                senderId,
                "Updated message",
                false,
                sentAt,
                "MessageText"
        );

        TelegramMessageEntity updatedMessage =
                telegramMessageRepository
                        .findByChatIdAndTelegramMessageId(
                                internalChatId,
                                telegramMessageId
                        )
                        .orElseThrow();

        assertThat(updatedMessage.getId())
                .isEqualTo(originalMessage.getId());

        assertThat(updatedMessage.getText())
                .isEqualTo("Updated message");

        assertThat(updatedMessage.getCreatedAt())
                .isEqualTo(originalMessage.getCreatedAt());

        assertThat(telegramMessageRepository.count())
                .isEqualTo(1L);
    }

    @Test
    void shouldAllowSameMessageIdInDifferentChats() {

        TelegramChatEntity firstChat = telegramChatRepository
                .findById(internalChatId)
                .orElseThrow();

        TelegramChatEntity secondChat = new TelegramChatEntity();

        secondChat.setTelegramAccount(firstChat.getTelegramAccount());
        secondChat.setTelegramChatId(20002L);
        secondChat.setTitle("Second Test Chat");
        secondChat.setType("ChatTypePrivate");
        secondChat.setUnreadCount(0);
        secondChat.setArchived(false);
        secondChat.setActive(true);

        secondChat = telegramChatRepository.save(secondChat);

        Long secondInternalChatId = secondChat.getId();
        Long telegramMessageId = 30001L;

        LocalDateTime sentAt = LocalDateTime.of(
                2026, 12, 1, 12, 0
        );

        telegramMessageService.saveOrUpdate(
                internalChatId,
                telegramMessageId,
                10001L,
                "First chat message",
                false,
                sentAt,
                "MessageText"
        );

        telegramMessageService.saveOrUpdate(
                secondInternalChatId,
                telegramMessageId,
                10001L,
                "Second chat message",
                false,
                sentAt,
                "MessageText"
        );


        TelegramMessageEntity firstMessage =
                telegramMessageRepository
                        .findByChatIdAndTelegramMessageId(
                                internalChatId,
                                telegramMessageId
                        )
                        .orElseThrow();

        TelegramMessageEntity secondMessage =
                telegramMessageRepository
                        .findByChatIdAndTelegramMessageId(
                                secondInternalChatId,
                                telegramMessageId
                        )
                        .orElseThrow();

        assertThat(firstMessage.getId())
                .isNotEqualTo(secondMessage.getId());

        assertThat(firstMessage.getTelegramMessageId())
                .isEqualTo(secondMessage.getTelegramMessageId());

        assertThat(firstMessage.getText())
                .isEqualTo("First chat message");

        assertThat(secondMessage.getText())
                .isEqualTo("Second chat message");

        assertThat(telegramMessageRepository.count())
                .isEqualTo(2L);
    }

    @Test
    void shouldHandleConcurrentUpserts() throws Exception {

        int taskCount = 100;
        int threadCount = 10;

        Long telegramMessageId = 30001L;

        LocalDateTime sentAt = LocalDateTime.of(
                2026, 12, 1, 12, 0
        );

        ExecutorService executor =
                Executors.newFixedThreadPool(threadCount);

        CountDownLatch readyLatch =
                new CountDownLatch(threadCount);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        List<CompletableFuture<Void>> futures =
                new ArrayList<>();

        try {
            for (int i = 0; i < taskCount; i++) {

                CompletableFuture<Void> future =
                        CompletableFuture.runAsync(() -> {

                            readyLatch.countDown();

                            try {
                                startLatch.await();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new CompletionException(e);
                            }

                            telegramMessageService.saveOrUpdate(
                                    internalChatId,
                                    telegramMessageId,
                                    10001L,
                                    "Concurrent message",
                                    false,
                                    sentAt,
                                    "MessageText"
                            );

                        }, executor);

                futures.add(future);
            }

            assertThat(readyLatch.await(10, TimeUnit.SECONDS))
                    .isTrue();

            startLatch.countDown();

            CompletableFuture.allOf(
                    futures.toArray(new CompletableFuture<?>[0])
            ).get(30, TimeUnit.SECONDS);

            assertThat(telegramMessageRepository.count())
                    .isEqualTo(1L);

            TelegramMessageEntity savedMessage =
                    telegramMessageRepository
                            .findByChatIdAndTelegramMessageId(
                                    internalChatId,
                                    telegramMessageId
                            )
                            .orElseThrow();

            assertThat(savedMessage.getText())
                    .isEqualTo("Concurrent message");

        } finally {
            startLatch.countDown();
            executor.shutdownNow();

            assertThat(executor.awaitTermination(
                    10, TimeUnit.SECONDS
            )).isTrue();
        }
    }

    @Test
    void shouldHandleConcurrentUpsertsWithVirtualThreads() throws Exception {

        int taskCount = 100;

        Long telegramMessageId = 30001L;

        LocalDateTime sentAt = LocalDateTime.of(
                2026, 12, 1, 12, 0
        );

        ExecutorService executor =
                Executors.newVirtualThreadPerTaskExecutor();

        CountDownLatch readyLatch =
                new CountDownLatch(taskCount);

        CountDownLatch startLatch =
                new CountDownLatch(1);

        List<CompletableFuture<Void>> futures =
                new ArrayList<>();

        try {

            for (int i = 0; i < taskCount; i++) {

                CompletableFuture<Void> future =
                        CompletableFuture.runAsync(() -> {

                            assertThat(Thread.currentThread().isVirtual())
                                    .isTrue();

                            readyLatch.countDown();

                            try {
                                startLatch.await();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                throw new CompletionException(e);
                            }

                            telegramMessageService.saveOrUpdate(
                                    internalChatId,
                                    telegramMessageId,
                                    10001L,
                                    "Virtual thread message",
                                    false,
                                    sentAt,
                                    "MessageText"
                            );

                        }, executor);

                futures.add(future);
            }

            assertThat(readyLatch.await(10, TimeUnit.SECONDS))
                    .isTrue();

            startLatch.countDown();

            CompletableFuture.allOf(
                    futures.toArray(new CompletableFuture<?>[0])
            ).get(30, TimeUnit.SECONDS);

            assertThat(telegramMessageRepository.count())
                    .isEqualTo(1L);

            TelegramMessageEntity savedMessage =
                    telegramMessageRepository
                            .findByChatIdAndTelegramMessageId(
                                    internalChatId,
                                    telegramMessageId
                            )
                            .orElseThrow();

            assertThat(savedMessage.getText())
                    .isEqualTo("Virtual thread message");

        } finally {
            startLatch.countDown();
            executor.shutdownNow();

            assertThat(executor.awaitTermination(
                    10, TimeUnit.SECONDS
            )).isTrue();
        }
    }
}
