package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.exception.EmailNotVerifiedException;
import com.vendora.exception.UnauthorizedException;
import com.vendora.repository.AppUserRepository;
import com.vendora.security.SessionService;
import com.vendora.util.Values;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final SessionService sessions;
    private final EmailVerificationService email;
    private final NotificationService notifications;
    private final BCryptPasswordEncoder passwordEncoder;

    public AuthService(AppUserRepository users,
                       SessionService sessions,
                       EmailVerificationService email,
                       NotificationService notifications,
                       BCryptPasswordEncoder passwordEncoder) {
        this.users = users;
        this.sessions = sessions;
        this.email = email;
        this.notifications = notifications;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Map<String, Object> login(String emailAddr, String password) {
        Optional<AppUser> userOpt = users.findByEmailIgnoreCase(emailAddr == null ? "" : emailAddr.trim());
        if (userOpt.isEmpty()) {
            throw new UnauthorizedException("Invalid email or password");
        }
        AppUser user = userOpt.get();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            throw new UnauthorizedException("Too many sign-in attempts. Try again in 15 minutes.");
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int used = user.getFailedLoginAttempts() == null ? 1 : user.getFailedLoginAttempts() + 1;
            if (used >= 5) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(Instant.now().plusSeconds(15 * 60));
            } else {
                user.setFailedLoginAttempts(used);
            }
            users.save(user);
            throw new UnauthorizedException("Invalid email or password");
        }
        if (Boolean.FALSE.equals(user.getEmailVerified())) {
            throw new EmailNotVerifiedException(user.getEmail());
        }
        sessions.openSession(user);
        users.save(user);
        Map<String, Object> session = toMap(user);
        session.put("token", user.getSessionToken());
        return session;
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        users.findBySessionToken(token.trim()).ifPresent(user -> {
            user.setSessionToken(null);
            user.setSessionExpiresAt(null);
            users.save(user);
        });
    }

    @Transactional
    public Map<String, Object> registerCustomer(Map<String, Object> body) {
        String emailAddr = Values.str(body.get("email"));
        if (users.findByEmailIgnoreCase(emailAddr).isPresent()) {
            throw new IllegalArgumentException("Email already registered");
        }
        AppUser user = new AppUser();
        user.setId(UUID.randomUUID().toString());
        user.setEmail(emailAddr);
        user.setName(Values.str(body.getOrDefault("full_name", body.get("name"))));
        user.setPhone(Values.str(body.get("phone")));
        user.setAddress(Values.str(body.get("address")));
        user.setRole("customer");
        user.setEmailVerified(false);
        user.setPasswordHash(passwordEncoder.encode(Values.str(body.get("password"))));
        users.save(user);
        notifications.add("admin", "user", "New customer registered: " + user.getEmail(), user.getId(), null);
        Map<String, Object> result = toMap(user);
        result.putAll(email.issue(user));
        email.confirmRegistration(user);
        return result;
    }

    @Transactional
    public Map<String, Object> requestPasswordReset(String emailAddr) {
        if (emailAddr == null || emailAddr.isBlank()) {
            throw new IllegalArgumentException("Enter your email address.");
        }
        AppUser user = users.findByEmailIgnoreCase(emailAddr.trim()).orElse(null);
        if (user == null) {
            return Map.of("sent", true, "delivery", "email");
        }
        long wait = resetWait(user);
        if (wait > 0) {
            throw new IllegalArgumentException("You can request another code in " + wait + " seconds.");
        }
        String code = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        user.setPasswordResetHash(Values.sha(user.getEmail().toLowerCase() + ":" + code));
        user.setPasswordResetExpiresAt(Instant.now().plusSeconds(600));
        user.setPasswordResetSentAt(Instant.now());
        user.setPasswordResetAttempts(0);
        String spaced = code.substring(0, 3) + " " + code.substring(3);
        String html = """
                <div style="margin:0;padding:24px;background:#f6f1ea;font-family:Georgia,serif;color:#2b241c;">
                  <div style="max-width:520px;margin:0 auto;background:#fff;border-radius:16px;padding:32px;">
                    <p style="margin:0 0 8px;letter-spacing:0.14em;text-transform:uppercase;font-size:12px;color:#bc8a5f;">Vendora</p>
                    <h1 style="margin:0 0 16px;font-size:28px;font-weight:500;">Reset your password</h1>
                    <p style="margin:0 0 20px;font-family:Arial,sans-serif;font-size:15px;line-height:1.5;">Enter this code on the Vendora reset page. It expires in 10 minutes.</p>
                    <p style="margin:0;font-size:32px;letter-spacing:0.28em;text-align:center;">%s</p>
                  </div>
                </div>
                """.formatted(spaced);
        boolean sent = email.deliver(user.getEmail(), "Reset your Vendora password", html);
        user.setPasswordResetPreview(sent ? null : code);
        users.save(user);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sent", true);
        body.put("delivery", sent ? "email" : "local");
        body.put("maskedEmail", Values.maskEmail(user.getEmail()));
        body.put("expiresInSeconds", 600);
        body.put("resendInSeconds", 60);
        if (!sent) {
            body.put("code", code);
        }
        return body;
    }

    @Transactional
    public Map<String, Object> resetPassword(String emailAddr, String code, String newPassword) {
        AppUser user = requireAccount(emailAddr);
        String digits = code == null ? "" : code.replaceAll("\\D", "");
        Values.requireStrongPassword(newPassword);
        if (user.getPasswordResetExpiresAt() == null || Instant.now().isAfter(user.getPasswordResetExpiresAt())
                || user.getPasswordResetHash() == null) {
            throw new IllegalArgumentException("This code has expired. Request a new one.");
        }
        int attempts = user.getPasswordResetAttempts() == null ? 0 : user.getPasswordResetAttempts();
        if (attempts >= 5) {
            throw new IllegalArgumentException("Too many incorrect attempts. Request a new code.");
        }
        if (!MessageDigest.isEqual(user.getPasswordResetHash().getBytes(StandardCharsets.UTF_8),
                Values.sha(user.getEmail().toLowerCase() + ":" + digits).getBytes(StandardCharsets.UTF_8))) {
            int used = attempts + 1;
            user.setPasswordResetAttempts(used);
            if (used >= 5) {
                user.setPasswordResetHash(null);
                user.setPasswordResetPreview(null);
            }
            users.save(user);
            int left = 5 - used;
            if (left <= 0) {
                throw new IllegalArgumentException("Too many incorrect attempts. Request a new code.");
            }
            throw new IllegalArgumentException("That code is incorrect. " + left + (left == 1 ? " attempt" : " attempts") + " left.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setPasswordResetHash(null);
        user.setPasswordResetExpiresAt(null);
        user.setPasswordResetAttempts(0);
        user.setPasswordResetPreview(null);
        users.save(user);
        return Map.of("reset", true, "email", user.getEmail());
    }

    @Transactional
    public Map<String, Object> changePassword(String emailAddr, String currentPassword, String newPassword) {
        AppUser user = requireAccount(emailAddr);
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect.");
        }
        Values.requireStrongPassword(newPassword);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("New password cannot be the same as your current password.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(user);
        return Map.of("updated", true);
    }

    public List<Map<String, Object>> listUsers(AppUser actor) {
        if (actor == null || !"admin".equals(actor.getRole())) {
            return List.of();
        }
        return users.findAll().stream().map(this::toMap).toList();
    }

    public Optional<Map<String, Object>> getUserById(String id) {
        return users.findById(id).map(this::toMap);
    }

    @Transactional
    public Map<String, Object> updateUser(String id, Map<String, Object> body) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (body.containsKey("name")) user.setName(Values.str(body.get("name")));
        if (body.containsKey("phone")) user.setPhone(Values.str(body.get("phone")));
        if (body.containsKey("address")) user.setAddress(Values.str(body.get("address")));
        if (body.containsKey("language")) user.setLanguage(Values.limit(Values.str(body.get("language")), 32));
        if (body.containsKey("notificationPreference")) {
            user.setNotificationPreference(Values.limit(Values.str(body.get("notificationPreference")), 32));
        }
        if (body.containsKey("marketingOffers")) {
            Object value = body.get("marketingOffers");
            user.setMarketingOffers(Boolean.TRUE.equals(value) || "true".equalsIgnoreCase(String.valueOf(value)));
        }
        users.save(user);
        return toMap(user);
    }

    public Map<String, Object> toMap(AppUser user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("name", user.getName());
        m.put("email", user.getEmail());
        m.put("role", user.getRole());
        m.put("phone", user.getPhone());
        m.put("address", user.getAddress());
        m.put("emailVerified", user.getEmailVerified() == null || user.getEmailVerified());
        m.put("language", user.getLanguage() == null ? "English" : user.getLanguage());
        m.put("notificationPreference", user.getNotificationPreference() == null ? "all" : user.getNotificationPreference());
        m.put("marketingOffers", user.getMarketingOffers() == null || user.getMarketingOffers());
        return m;
    }

    private AppUser requireAccount(String emailAddr) {
        if (emailAddr == null || emailAddr.isBlank()) {
            throw new IllegalArgumentException("Enter your email address.");
        }
        return users.findByEmailIgnoreCase(emailAddr.trim())
                .orElseThrow(() -> new IllegalArgumentException("We could not find an account for that email."));
    }

    private long resetWait(AppUser user) {
        if (user.getPasswordResetSentAt() == null) {
            return 0;
        }
        long elapsed = Duration.between(user.getPasswordResetSentAt(), Instant.now()).getSeconds();
        return Math.max(0, 60 - elapsed);
    }
}
