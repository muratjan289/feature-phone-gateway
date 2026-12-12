package com.murat.featurephone.security;


import com.murat.featurephone.persistence.repository.GatewayUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.security.Principal;

@Component
@RequiredArgsConstructor
public class GatewayUserResolver {
    private final GatewayUserRepository gatewayUserRepository;


    /**
     * Resolves the authenticated user's internal identifier.
     *
     * @throws IllegalStateException if the principal is missing
     * or the corresponding gateway user does not exist
     */
    public Long resolveUserId(Principal  principal) {
        if (principal == null) {
            throw new IllegalStateException(
                    "Authentication is required"
            );
        }
        return gatewayUserRepository
                .findByUsername(principal.getName())
                .orElseThrow(() -> new IllegalStateException(
                        "Authenticated gateway user not found"
                ))
                .getId();

    }

}
