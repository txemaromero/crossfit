package com.wodtracker.users.service;

import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.LoginRequest;
import com.wodtracker.users.dto.LoginResponse;
import com.wodtracker.users.dto.RegisterRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.ConflictException;
import com.wodtracker.users.exception.EmailNotVerifiedException;
import com.wodtracker.users.exception.InvalidCredentialsException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import com.wodtracker.users.security.JwtTokenService;
import com.wodtracker.users.security.JwtTokenService.IssuedToken;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Sign-up (RF-01) with e-mail verification (D-50) and login with e-mail and password (RF-02). */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final UserMapper userMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final EmailVerificationService emailVerificationService;
    private volatile String dummyHash;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = User.normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Ya existe una cuenta con el email " + email);
        }
        User user = userMapper.fromRegistration(request, passwordEncoder.encode(request.password()));
        String verificationToken = emailVerificationService.newLink(user);
        user = userRepository.save(user);
        eventPublisher.publishEvent(
                new UserRegisteredEvent(user.getId(), user.getEmail(), user.getName(), verificationToken));
        log.info("User {} registered", user.getId());
        return userMapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<User> found = userRepository.findByEmail(User.normalizeEmail(request.email()));
        if (found.isEmpty()) {
            // Spend the same BCrypt time as a real check so response times do not reveal registered e-mails.
            passwordEncoder.matches(request.password(), dummyHash());
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            log.info("Failed login for user {}", user.getId());
            throw new InvalidCredentialsException();
        }
        if (!user.isEmailVerified()) {
            log.info("Login of user {} refused: e-mail not verified", user.getId());
            throw new EmailNotVerifiedException();
        }
        IssuedToken token = jwtTokenService.issue(user);
        return new LoginResponse(token.value(), LoginResponse.BEARER, token.expiresInSeconds(),
                userMapper.toResponse(user));
    }

    /** Hash of a random value nobody knows, created on first use with the configured encoder. */
    private String dummyHash() {
        String hash = dummyHash;
        if (hash == null) {
            hash = passwordEncoder.encode(UUID.randomUUID().toString());
            dummyHash = hash;
        }
        return hash;
    }
}
