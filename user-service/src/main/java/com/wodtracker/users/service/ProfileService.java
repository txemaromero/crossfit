package com.wodtracker.users.service;

import com.wodtracker.users.domain.User;
import com.wodtracker.users.dto.ChangePasswordRequest;
import com.wodtracker.users.dto.UpdateProfileRequest;
import com.wodtracker.users.dto.UserResponse;
import com.wodtracker.users.exception.BadRequestException;
import com.wodtracker.users.exception.NotFoundException;
import com.wodtracker.users.mapper.UserMapper;
import com.wodtracker.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The authenticated user's own profile (HU-07). */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long userId) {
        return userMapper.toResponse(findUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = findUser(userId);
        userMapper.applyProfile(request, user);
        return userMapper.toResponse(user);
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw BadRequestException.forField("currentPassword", "La contraseña actual no es correcta");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw BadRequestException.forField("newPassword", "La nueva contraseña debe ser distinta de la actual");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        log.info("User {} changed the password", userId);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> NotFoundException.user(userId));
    }
}
