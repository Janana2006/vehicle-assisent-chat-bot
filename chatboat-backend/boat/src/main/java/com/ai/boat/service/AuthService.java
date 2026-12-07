package com.ai.boat.service;

import com.ai.boat.dto.AuthDtos.*;
import com.ai.boat.entity.User;
import com.ai.boat.exception.ApiException;
import com.ai.boat.repository.UserRepository;
import com.ai.boat.security.PasswordHasher;
import com.ai.boat.security.TokenService;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository users;
    private final TokenService tokens;

    public AuthService(UserRepository users, TokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) throw ApiException.conflict("An account with this email already exists.");
        User u = new User();
        u.setFullName(req.fullName().trim());
        u.setEmail(email);
        u.setPasswordHash(PasswordHasher.hash(req.password()));
        u = users.save(u);
        return new AuthResponse(tokens.issue(u.getId()), u.getId(), u.getFullName(), u.getEmail());
    }

    public AuthResponse login(LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase(Locale.ROOT))
                .filter(x -> PasswordHasher.matches(req.password(), x.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("Invalid email or password."));
        return new AuthResponse(tokens.issue(u.getId()), u.getId(), u.getFullName(), u.getEmail());
    }
}
