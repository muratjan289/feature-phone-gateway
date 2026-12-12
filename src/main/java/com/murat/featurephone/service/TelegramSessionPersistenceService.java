package com.murat.featurephone.service;

import com.murat.featurephone.persistence.entity.GatewayUserEntity;
import com.murat.featurephone.persistence.entity.TelegramAccountEntity;
import com.murat.featurephone.persistence.entity.TelegramSessionEntity;
import com.murat.featurephone.persistence.repository.GatewayUserRepository;
import com.murat.featurephone.persistence.repository.TelegramSessionRepository;
import com.murat.featurephone.telegram.session.TelegramSessionDescriptor;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TelegramSessionPersistenceService {

    private final TelegramSessionRepository sessionRepository;
    private final TelegramAccountService telegramAccountService;
    private final GatewayUserRepository gatewayUserRepository;
    private final EntityManager entityManager;


    @Transactional
    public void createSession(UUID sessionId, Long gatewayUserId) {

        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(gatewayUserId);

        GatewayUserEntity gatewayUser = gatewayUserRepository.findById(gatewayUserId)
                .orElseThrow(() -> new IllegalArgumentException("Gateway user not found" + gatewayUserId ));

        TelegramSessionEntity telegramSession = new TelegramSessionEntity();
        telegramSession.setId(sessionId);
        telegramSession.setGatewayUser(gatewayUser);
        telegramSession.setRestoreEnabled(false);

        entityManager.persist(telegramSession);
    }

    @Transactional
    public Long bindTelegramAccount(
            UUID sessionId,
            Long gatewayUserId,
            Long telegramUserId
    ) {

        Objects.requireNonNull(sessionId);
        Objects.requireNonNull(gatewayUserId);
        Objects.requireNonNull(telegramUserId);

        TelegramSessionEntity session = sessionRepository
                .findForUpdate(sessionId, gatewayUserId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Telegram session not found: " + sessionId
                ));

        TelegramAccountEntity existingAccount =
                session.getTelegramAccount();

        if (existingAccount != null) {

            if (!Objects.equals(
                    existingAccount.getTelegramUserId(),
                    telegramUserId
            )) {
                throw new IllegalStateException(
                        "Telegram session is already bound to another account"
                );
            }

            if (!session.isRestoreEnabled()) {
                throw new IllegalStateException(
                        "Telegram session has been disabled: " + sessionId
                );
            }

            return existingAccount.getId();
        }

        TelegramAccountEntity account =
                telegramAccountService.getOrCreateTelegramAccount(
                        gatewayUserId,
                        telegramUserId
                );

        sessionRepository
                .findByTelegramAccountIdAndRestoreEnabledTrue(account.getId())
                .ifPresent(activeSession -> {
                    throw new IllegalStateException(
                            "Telegram account already has an active session"
                    );
                });

        session.setTelegramAccount(account);
        session.setRestoreEnabled(true);

        return account.getId();
    }

    @Transactional(readOnly = true)
    public List<TelegramSessionDescriptor> findRestorableSessions() {

        return sessionRepository
                .findAllByRestoreEnabledTrue()
                .stream()
                .map(session -> new TelegramSessionDescriptor(
                        session.getId(),
                        session.getGatewayUser().getId()
                ))
                .toList();
    }




}
