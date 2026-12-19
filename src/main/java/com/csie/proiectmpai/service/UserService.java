package com.csie.proiectmpai.service;

import com.csie.proiectmpai.model.dto.UserSummaryDto;
import com.csie.proiectmpai.model.entity.User;
import com.csie.proiectmpai.model.enumtype.UserRole;
import com.csie.proiectmpai.model.form.RegistrationForm;
import com.csie.proiectmpai.repository.UserRepository;
import com.csie.proiectmpai.exception.DuplicateResourceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public User registerCustomer(RegistrationForm form) {
        final String username = form.getUsername().trim().toLowerCase(Locale.ROOT);
        final String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        final String fullName = form.getFullName().trim();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered.");
        }

        final User user = User.builder()
                .username(username)
                .email(email)
                .fullName(fullName)
                .passwordHash(passwordEncoder.encode(form.getPassword()))
                .role(UserRole.CUSTOMER)
                .enabled(true)
                .build();

        final User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateResourceException("Username or email is already registered.", ex);
        }
        log.info("Registered new customer account: id={}, username={}",
                savedUser.getId(), savedUser.getUsername());
        return savedUser;
    }

    @Transactional(readOnly = true)
    public List<UserSummaryDto> getAllCustomers() {
        return userRepository.findAllByRoleOrderByFullNameAsc(UserRole.CUSTOMER).stream()
                .map(user -> UserSummaryDto.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .build())
                .toList();
    }
}
