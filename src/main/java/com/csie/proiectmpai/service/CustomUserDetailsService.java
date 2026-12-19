package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        final String normalizedUsername = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        final User user = userRepository.findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(() -> {
                    log.debug("Authentication failed: username '{}' not found", normalizedUsername);
                    return new UsernameNotFoundException("User not found: " + normalizedUsername);
                });
        return CustomUserDetails.from(user);
    }
}
