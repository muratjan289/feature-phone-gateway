package com.murat.featurephone.telegram;

import org.springframework.stereotype.Component;

@Component
public class TelegramSessionContext {

    private volatile Long internalAccountId;

    public void initialize(Long internalAccountId) {
        this.internalAccountId = internalAccountId;
    }

    public Long getInternalAccountId() {
        return internalAccountId;
    }

    public boolean isInitialized() {
        return internalAccountId != null;
    }

    public void clear(){
        this.internalAccountId = null;
    }
}
