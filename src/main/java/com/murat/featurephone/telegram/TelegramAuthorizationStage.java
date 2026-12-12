package com.murat.featurephone.telegram;

public enum TelegramAuthorizationStage {
    INITIALIZING,
    WAIT_PHONE_NUMBER,
    WAIT_CODE,
    WAIT_PASSWORD,
    READY,
    LOGGING_OUT,
    CLOSING,
    CLOSED,
    UNSUPPORTED
}
