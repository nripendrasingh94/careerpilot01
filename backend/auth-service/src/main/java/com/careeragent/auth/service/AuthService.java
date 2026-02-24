package com.careeragent.auth.service;

import com.careeragent.auth.dto.AuthResponse;
import com.careeragent.auth.dto.LoginRequest;
import com.careeragent.auth.dto.RegisterRequest;
import com.careeragent.auth.entity.RefreshToken;
import com.careeragent.auth.entity.User;
import com.careeragent.auth.repository.RefreshTokenRepository;
import com.careeragent.auth.repository.UserRepository;
import com.careeragent.common.entity.Tenant;
import com.careeragent.common.exception.CareerAgentException;
import com.careeragent.common.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Check if user already exists
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new CareerAgentException("Email already registered", HttpStatus.CONFLICT);
        }

        // Create new tenant for individual user
        UUID tenantId = UUID.randomUUID();
        
        // Create user
        User user = new User();
        user.setTenantId(tenantId);
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(User.Role.USER);
        user.setEmailVerified(false);
        
        user = userRepository.save(user);

        log.info("User registered: {}", user.getEmail());

        return generateAuthResponse(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new CareerAgentException("Invalid email or password", HttpStatus.UNAUTHORIZED));

        if (!user.isActive()) {
            throw new CareerAgentException("Account is deactivated", HttpStatus.FORBIDDEN);
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new CareerAgentException("Invalid email or password", HttpStatus.UNAUTHORIZED);
        }

        // Revoke all existing refresh tokens for this user
        refreshTokenRepository.deleteByUserId(user.getId());

        log.info("User logged in: {}", user.getEmail());

        return generateAuthResponse(user);
    }

    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        RefreshToken token = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new CareerAgentException("Invalid refresh token", HttpStatus.UNAUTHORIZED));

        if (token.isExpired() || token.isRevoked()) {
            throw new CareerAgentException("Refresh token expired", HttpStatus.UNAUTHORIZED);
        }

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new CareerAgentException("User not found", HttpStatus.NOT_FOUND));

        // Revoke old refresh token
        token.setRevoked(true);
        refreshTokenRepository.save(token);

        return generateAuthResponse(user);
    }

    @Transactional
    public void logout(UUID userId) {
        refreshTokenRepository.deleteByUserId(userId);
        log.info("User logged out: {}", userId);
    }

    private AuthResponse generateAuthResponse(User user) {
        String accessToken = jwtTokenProvider.generateToken(
                user.getId(),
                user.getTenantId(),
                user.getEmail(),
                user.getRole().name()
        );

        String refreshTokenValue = jwtTokenProvider.generateRefreshToken(user.getId());

        // Save refresh token
        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUserId(user.getId());
        refreshToken.setToken(refreshTokenValue);
        refreshToken.setExpiryDate(LocalDateTime.now().plusDays(7));
        refreshTokenRepository.save(refreshToken);

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshTokenValue)
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getExpirationTime())
                .userId(user.getId())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
    }
}
