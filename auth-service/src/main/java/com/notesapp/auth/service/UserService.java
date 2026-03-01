package com.notesapp.auth.service;

import com.notesapp.auth.dto.AuthDtos.RegisterRequest;
import com.notesapp.auth.dto.AuthDtos.UserResponse;
import com.notesapp.auth.entity.RoleEntity;
import com.notesapp.auth.entity.UserEntity;
import com.notesapp.auth.enums.Role;
import com.notesapp.auth.exception.ResourceNotFoundException;
import com.notesapp.auth.exception.UserAlreadyExistsException;
import com.notesapp.auth.repository.RoleRepository;
import com.notesapp.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository    userRepository;
    private final RoleRepository    roleRepository;
    private final PasswordEncoder   passwordEncoder;

    /**
     * Register a new user.
     *
     * Default role: ROLE_NOTE_OWNER — full control over their own data.
     * ROLE_NOTE_VIEWER is assigned dynamically when another user shares a note.
     */
    @Transactional
    public UserResponse register(RegisterRequest request) {
        validateUniqueConstraints(request.username(), request.email());

        RoleEntity ownerRole = roleRepository.findByName(Role.ROLE_NOTE_OWNER)
                .orElseThrow(() -> new ResourceNotFoundException(
                    "Default role ROLE_NOTE_OWNER not found. Ensure schema.sql ran correctly."));

        UserEntity user = UserEntity.builder()
                .username(request.username())
                .email(request.email().toLowerCase())   // Normalize email
                .passwordHash(passwordEncoder.encode(request.password()))
                .fullName(request.fullName())
                .enabled(true)
                .accountLocked(false)
                .roles(Set.of(ownerRole))
                .build();

        UserEntity saved = userRepository.save(user);
        log.info("New user registered — id: {}, username: {}, role: {}",
                saved.getId(), saved.getUsername(), Role.ROLE_NOTE_OWNER);

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        return userRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    @Transactional(readOnly = true)
    public UserResponse getUserByUsername(String username) {
        return userRepository.findByUsernameWithRoles(username)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
    }

    // ─── Private helpers ────────────────────────────────────────────────────

    private void validateUniqueConstraints(String username, String email) {
        if (userRepository.existsByUsername(username)) {
            throw new UserAlreadyExistsException(
                "Username '" + username + "' is already taken. Please choose another.");
        }
        if (userRepository.existsByEmail(email.toLowerCase())) {
            throw new UserAlreadyExistsException(
                "An account with email '" + email + "' already exists.");
        }
    }

    private UserResponse toResponse(UserEntity user) {
        Set<String> roleNames = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());

        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                roleNames,
                user.getCreatedAt()
        );
    }
}
