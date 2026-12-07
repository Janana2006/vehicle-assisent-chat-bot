package com.ai.boat.security;

import com.ai.boat.entity.User;
import com.ai.boat.exception.ApiException;
import com.ai.boat.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * No login needed. Each browser sends a random "X-Guest-Id"; we keep one hidden guest user per browser so
 * every visitor has their own private chats. (If a valid login token is sent, that user is used instead.)
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    public static final String USER_ID = "authUserId";
    private final TokenService tokens;
    private final UserRepository users;

    public AuthInterceptor(TokenService tokens, UserRepository users) {
        this.tokens = tokens;
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;

        String h = req.getHeader("Authorization");
        Long id = (h != null && h.startsWith("Bearer ")) ? tokens.verify(h.substring(7)) : null;

        if (id == null) {
            String guest = req.getHeader("X-Guest-Id");
            if (guest == null || !guest.matches("[A-Za-z0-9-]{8,64}")) {
                throw ApiException.badRequest("Missing guest id.");
            }
            String email = "guest-" + guest + "@guest.local";
            id = users.findByEmail(email).orElseGet(() -> {
                User u = new User();
                u.setFullName("Guest");
                u.setEmail(email);
                u.setPasswordHash("!");
                return users.save(u);
            }).getId();
        }
        req.setAttribute(USER_ID, id);
        return true;
    }
}