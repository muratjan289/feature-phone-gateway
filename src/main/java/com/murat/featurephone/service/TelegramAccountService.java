package com.murat.featurephone.service;

import com.murat.featurephone.persistence.entity.TelegramAccountEntity;
import com.murat.featurephone.persistence.repository.TelegramAccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TelegramAccountService {

    private final TelegramAccountRepository telegramAccountRepository;

    @Transactional
    public TelegramAccountEntity getOrCreateTelegramAccount(
            Long gatewayUserId,
            Long telegramUserId
    ) {

        Objects.requireNonNull(gatewayUserId);
        Objects.requireNonNull(telegramUserId);

        telegramAccountRepository.insertIfAbsent(
                gatewayUserId,
                telegramUserId
        );

        return telegramAccountRepository
                .findByUserIdAndTelegramUserId(
                        gatewayUserId,
                        telegramUserId
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Telegram account not found after insert: " +
                                telegramUserId
                ));
    }
}