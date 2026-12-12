package com.murat.featurephone.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "telegram_session")
@Getter
@Setter
public class TelegramSessionEntity {


    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gateway_user_id", nullable = false)
    private GatewayUserEntity gatewayUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "telegram_account_id")
    private TelegramAccountEntity telegramAccount;

    @Column(name = "restore_enabled", nullable = false)
    private boolean restoreEnabled = false;

    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false
    )
    private Instant createdAt;

    @Column(
            name = "updated_at",
            nullable = false,
            insertable = false
    )
    private Instant updatedAt;

    @PreUpdate
    private void onUpdate() {
        this.updatedAt = Instant.now();
    }
}