package com.murat.featurephone.security;

import com.murat.featurephone.persistence.entity.GatewayUserEntity;
import com.murat.featurephone.persistence.repository.GatewayUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads gateway user credentials from persistent storage
 * for Spring Security authentication.
 */
@Service
@RequiredArgsConstructor
public class GatewayUserDetailsService implements UserDetailsService {

    private final GatewayUserRepository gatewayUserRepository;

    @Override
    public UserDetails loadUserByUsername(String username) {

        GatewayUserEntity user = gatewayUserRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found"));

        if (user.getPasswordHash() == null) {
            throw new UsernameNotFoundException("User not found");
        }

        return User.withUsername(user.getUsername())
                .password(user.getPasswordHash())
                .roles("USER")
                .build();
    }
}