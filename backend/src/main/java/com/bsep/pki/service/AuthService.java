package com.bsep.pki.service;

import com.bsep.pki.dto.LoginRequest;
import com.bsep.pki.dto.LoginResponse;
import com.bsep.pki.model.User;
import com.bsep.pki.repository.UserRepository;
import com.bsep.pki.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    public LoginResponse login(LoginRequest req) {
        User user = userRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> {
                    AUDIT.info("Login failed - user not found: {}", req.getEmail());
                    return new RuntimeException("Invalid credentials");
                });

        if (!user.isEnabled()) {
            AUDIT.info("Login failed - account not enabled: {}", req.getEmail());
            throw new RuntimeException("Account not activated");
        }

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            AUDIT.info("Login failed - bad password: {}", req.getEmail());
            throw new RuntimeException("Invalid credentials");
        }

        String token = tokenProvider.generateToken(user.getEmail(), user.getRole().name());
        AUDIT.info("Login success: email={}, role={}", user.getEmail(), user.getRole());

        return new LoginResponse(token, user.getEmail(), user.getRole().name(),
                user.getFirstName(), user.getLastName());
    }
}
