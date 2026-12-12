package com.vendora.security;

import com.vendora.entity.AppUser;
import com.vendora.exception.ForbiddenException;
import com.vendora.exception.UnauthorizedException;
import com.vendora.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class SessionService {

    private final AppUserRepository users;

    public SessionService(AppUserRepository users) {
        this.users = users;
    }

    public String token(String access, HttpServletRequest request) {
        if (access != null && !access.isBlank()) return access;
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7).trim();
        }
        return "";
    }

    public void openSession(AppUser user) {
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setSessionToken(UUID.randomUUID().toString());
        user.setSessionExpiresAt(Instant.now().plusSeconds(12 * 3600));
    }

    @Transactional
    public AppUser requireUser(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Sign in to continue.");
        }
        AppUser user = users.findBySessionToken(token.trim())
                .orElseThrow(() -> new UnauthorizedException("Sign in to continue."));
        if (user.getSessionExpiresAt() == null || !user.getSessionExpiresAt().isAfter(Instant.now())) {
            user.setSessionToken(null);
            user.setSessionExpiresAt(null);
            users.save(user);
            throw new UnauthorizedException("Your session has expired. Sign in again.");
        }
        return user;
    }

    public AppUser optionalUser(String token) {
        try {
            return requireUser(token);
        } catch (UnauthorizedException ex) {
            return null;
        }
    }

    public AppUser requireAdmin(String token) {
        AppUser user = requireUser(token);
        if (!"admin".equals(user.getRole())) {
            throw new ForbiddenException("Admin access is required.");
        }
        return user;
    }

    public AppUser requireRole(String token, String... roles) {
        AppUser user = requireUser(token);
        for (String role : roles) {
            if (role.equals(user.getRole())) return user;
        }
        throw new ForbiddenException("You do not have access to this action.");
    }
}
