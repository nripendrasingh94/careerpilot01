package com.careeragent.auth.controller;

import com.careeragent.auth.dto.AuthResponse;
import com.careeragent.auth.dto.LoginRequest;
import com.careeragent.auth.dto.RegisterRequest;
import com.careeragent.auth.service.AuthService;
import com.careeragent.common.security.JwtTokenProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refreshToken(@RequestBody Map<String, String> request) {
        String refreshToken = request.get("refreshToken");
        return ResponseEntity.ok(authService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        UUID userId = jwtTokenProvider.getUserIdFromToken(token);
        authService.logout(userId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/validate")
    public ResponseEntity<Map<String, Object>> validateToken(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader.replace("Bearer ", "");
        boolean isValid = jwtTokenProvider.validateToken(token);
        
        if (isValid) {
            return ResponseEntity.ok(Map.of(
                    "valid", true,
                    "userId", jwtTokenProvider.getUserIdFromToken(token),
                    "tenantId", jwtTokenProvider.getTenantIdFromToken(token),
                    "email", jwtTokenProvider.getEmailFromToken(token)
            ));
        } else {
            return ResponseEntity.ok(Map.of("valid", false));
        }
    }
}
