package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.entity.StoreMessage;
import com.vendora.repository.AppUserRepository;
import com.vendora.repository.StoreMessageRepository;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final int CODE_TTL_SECONDS = 600;
    private static final int RESEND_SECONDS = 60;
    private static final int MAX_ATTEMPTS = 5;
    private static final String PEPPER = "vendora-mail";

    private final AppUserRepository userRepository;
    private final StoreMessageRepository messageRepository;
    private final SecureRandom random = new SecureRandom();

    @Value("${vendora.mail.host:}")
    private String host;

    @Value("${vendora.mail.port:587}")
    private int port;

    @Value("${vendora.mail.username:}")
    private String username;

    @Value("${vendora.mail.password:}")
    private String password;

    @Value("${vendora.mail.from:Vendora Beauty Store <vendorabeautystore@gmail.com>}")
    private String from;

    @Value("${vendora.mail.owner:vendorabeautystore@gmail.com}")
    private String owner;

    public EmailVerificationService(AppUserRepository userRepository, StoreMessageRepository messageRepository) {
        this.userRepository = userRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional
    public Map<String, Object> issueForEmail(String email) {
        return issue(requireUser(email));
    }

    @Transactional
    public Map<String, Object> issue(AppUser user) {
        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            throw new IllegalArgumentException("This email is already verified.");
        }
        long wait = resendWait(user);
        if (wait > 0) {
            throw new IllegalArgumentException("You can request another code in " + wait + " seconds.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        String token = HexFormat.of().formatHex(random.generateSeed(32));
        user.setEmailVerified(false);
        user.setVerificationCodeHash(hash(user.getEmail().toLowerCase() + ":" + code));
        user.setVerificationTokenHash(hash(token));
        user.setVerificationExpiresAt(Instant.now().plusSeconds(CODE_TTL_SECONDS));
        user.setVerificationSentAt(Instant.now());
        user.setVerificationAttempts(0);

        boolean sent = send(user, code, token);
        user.setVerificationPreview(sent ? null : code);
        userRepository.save(user);
        return payload(user, sent ? null : code, sent ? "email" : "local");
    }

    public void confirmRegistration(AppUser user) {
        String name = escape(user.getName() == null || user.getName().isBlank() ? "there" : user.getName());
        deliver(user.getEmail(), "Vendora registration confirmed", """
                <div style="margin:0;padding:24px;background:#f6f1ea;font-family:Georgia,serif;color:#2b241c;">
                  <div style="max-width:520px;margin:0 auto;background:#fff;border-radius:16px;padding:32px;">
                    <p style="margin:0 0 8px;letter-spacing:0.14em;text-transform:uppercase;font-size:12px;color:#bc8a5f;">Vendora</p>
                    <h1 style="margin:0 0 16px;font-size:28px;font-weight:500;">Registration confirmed</h1>
                    <p style="margin:0 0 16px;font-family:Arial,sans-serif;font-size:15px;line-height:1.5;">Hello %s,</p>
                    <p style="margin:0;font-family:Arial,sans-serif;font-size:15px;line-height:1.5;">Your Vendora account is registered. A separate email from Vendora Beauty Store contains the 6-digit code that confirms this address. It expires in 10 minutes.</p>
                  </div>
                </div>
                """.formatted(name));
        if (owner != null && !owner.isBlank() && !owner.equalsIgnoreCase(user.getEmail())) {
            deliver(owner, "New Vendora registration",
                    "<p>" + name + " registered at Vendora with " + escape(user.getEmail()) + ".</p>");
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> status(String email) {
        AppUser user = requireUser(email);
        String code = localCode(user);
        boolean local = code != null || !smtpReady();
        return payload(user, code, local ? "local" : "email");
    }

    @Transactional
    public Map<String, Object> verifyCode(String email, String code) {
        AppUser user = requireUser(email);
        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            return Map.of("verified", true, "email", user.getEmail());
        }
        String digits = code == null ? "" : code.replaceAll("\\D", "");
        if (digits.length() != 6) {
            throw new IllegalArgumentException("Enter the 6-digit code from the email.");
        }
        if (user.getVerificationExpiresAt() == null || Instant.now().isAfter(user.getVerificationExpiresAt())
                || user.getVerificationCodeHash() == null) {
            throw new IllegalArgumentException("This code has expired. Request a new one.");
        }
        int attempts = user.getVerificationAttempts() == null ? 0 : user.getVerificationAttempts();
        if (attempts >= MAX_ATTEMPTS) {
            throw new IllegalArgumentException("Too many incorrect attempts. Request a new code.");
        }
        if (!matches(user.getVerificationCodeHash(), user.getEmail().toLowerCase() + ":" + digits)) {
            int used = attempts + 1;
            user.setVerificationAttempts(used);
            if (used >= MAX_ATTEMPTS) {
                user.setVerificationCodeHash(null);
                user.setVerificationTokenHash(null);
                user.setVerificationPreview(null);
            }
            userRepository.save(user);
            int left = MAX_ATTEMPTS - used;
            if (left <= 0) {
                throw new IllegalArgumentException("Too many incorrect attempts. Request a new code.");
            }
            throw new IllegalArgumentException("That code is incorrect. " + left + (left == 1 ? " attempt" : " attempts") + " left.");
        }
        markVerified(user);
        return Map.of("verified", true, "email", user.getEmail());
    }

    @Transactional
    public boolean verifyToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        AppUser user = userRepository.findByVerificationTokenHash(hash(token.trim())).orElse(null);
        if (user == null || Boolean.TRUE.equals(user.getEmailVerified())) {
            return user != null;
        }
        if (user.getVerificationExpiresAt() == null || Instant.now().isAfter(user.getVerificationExpiresAt())) {
            return false;
        }
        markVerified(user);
        return true;
    }

    private void markVerified(AppUser user) {
        user.setEmailVerified(true);
        user.setVerificationCodeHash(null);
        user.setVerificationTokenHash(null);
        user.setVerificationExpiresAt(null);
        user.setVerificationAttempts(0);
        user.setVerificationPreview(null);
        userRepository.save(user);
    }

    private AppUser requireUser(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Enter the email address you used to register.");
        }
        return userRepository.findByEmailIgnoreCase(email.trim())
                .orElseThrow(() -> new IllegalArgumentException("We could not find an account for that email."));
    }

    private String localCode(AppUser user) {
        if (Boolean.TRUE.equals(user.getEmailVerified())) {
            return null;
        }
        if (user.getVerificationPreview() == null || user.getVerificationPreview().isBlank()) {
            return null;
        }
        if (user.getVerificationExpiresAt() == null || Instant.now().isAfter(user.getVerificationExpiresAt())) {
            return null;
        }
        return user.getVerificationPreview();
    }

    private Map<String, Object> payload(AppUser user, String code, String delivery) {
        Map<String, Object> body = new LinkedHashMap<>();
        boolean verified = Boolean.TRUE.equals(user.getEmailVerified());
        body.put("email", user.getEmail());
        body.put("maskedEmail", mask(user.getEmail()));
        body.put("verified", verified);
        body.put("expiresInSeconds", verified ? 0 : secondsUntil(user.getVerificationExpiresAt()));
        body.put("resendInSeconds", verified ? 0 : resendWait(user));
        body.put("delivery", verified ? "email" : delivery);
        if (!verified && code != null) {
            body.put("code", code);
        }
        return body;
    }

    private long resendWait(AppUser user) {
        if (user.getVerificationSentAt() == null) {
            return 0;
        }
        long elapsed = Duration.between(user.getVerificationSentAt(), Instant.now()).getSeconds();
        return Math.max(0, RESEND_SECONDS - elapsed);
    }

    private long secondsUntil(Instant instant) {
        if (instant == null) {
            return 0;
        }
        return Math.max(0, Duration.between(Instant.now(), instant).getSeconds());
    }

    private boolean smtpReady() {
        return host != null && !host.isBlank()
                && username != null && !username.isBlank()
                && password != null && !password.isBlank();
    }

    public boolean deliver(String to, String subject, String html) {
        StoreMessage saved = new StoreMessage();
        saved.setId(java.util.UUID.randomUUID().toString());
        saved.setRecipient(to);
        saved.setSubject(subject);
        saved.setBody(html);
        saved.setCreatedAt(java.time.Instant.now());
        saved.setDelivered(false);
        if (!smtpReady()) {
            messageRepository.save(saved);
            log.info("Gmail is not ready. Message for {} is in the Vendora inbox.", to);
            return false;
        }
        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", host);
            props.put("mail.smtp.port", String.valueOf(port));
            props.put("mail.smtp.connectiontimeout", "8000");
            props.put("mail.smtp.timeout", "8000");
            props.put("mail.smtp.writetimeout", "8000");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.ssl.trust", host);
            props.put("mail.smtp.ssl.protocols", "TLSv1.2");
            if (port == 465) {
                props.put("mail.smtp.ssl.enable", "true");
            } else {
                props.put("mail.smtp.starttls.enable", "true");
                props.put("mail.smtp.starttls.required", "true");
            }
            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            });

            MimeMessage message = new MimeMessage(session);
            message.setFrom(InternetAddress.parse(from)[0]);
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
            message.setSubject(subject, "UTF-8");
            message.setContent(html, "text/html; charset=UTF-8");
            Transport.send(message);
            saved.setDelivered(true);
            messageRepository.save(saved);
            return true;
        } catch (Exception ex) {
            messageRepository.save(saved);
            log.warn("Could not send email to {}: {}", to, ex.getMessage());
            return false;
        }
    }

    public java.util.List<java.util.Map<String, Object>> inbox(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Enter the email address on the account.");
        }
        return messageRepository.findByRecipientIgnoreCaseOrderByCreatedAtDesc(email.trim()).stream().map(message -> {
            java.util.Map<String, Object> row = new java.util.LinkedHashMap<>();
            row.put("id", message.getId());
            row.put("subject", message.getSubject());
            row.put("body", message.getBody());
            row.put("delivered", message.isDelivered());
            row.put("createdAt", message.getCreatedAt() != null ? message.getCreatedAt().toString() : null);
            return row;
        }).toList();
    }

    private boolean send(AppUser user, String code, String token) {
        return deliver(user.getEmail(), "Verify your Vendora account", html(user, code, token));
    }

    private String html(AppUser user, String code, String token) {
        String name = escape(user.getName() == null || user.getName().isBlank() ? "there" : user.getName());
        String link = "http://localhost:8080/Vendora/api/auth/verify-email/link?token=" + token;
        String spaced = code.substring(0, 3) + " " + code.substring(3);
        return """
                <div style="margin:0;padding:24px;background:#f6f1ea;font-family:Georgia,serif;color:#2b241c;">
                  <div style="max-width:520px;margin:0 auto;background:#fff;border-radius:16px;padding:32px;">
                    <p style="margin:0 0 8px;letter-spacing:0.14em;text-transform:uppercase;font-size:12px;color:#bc8a5f;">Vendora</p>
                    <h1 style="margin:0 0 16px;font-size:28px;font-weight:500;">Confirm your email</h1>
                    <p style="margin:0 0 16px;font-family:Arial,sans-serif;font-size:15px;line-height:1.5;">Hello %s,</p>
                    <p style="margin:0 0 20px;font-family:Arial,sans-serif;font-size:15px;line-height:1.5;">Use this code to activate your Vendora account. It expires in 10 minutes.</p>
                    <p style="margin:0 0 24px;font-size:32px;letter-spacing:0.28em;text-align:center;">%s</p>
                    <p style="margin:0 0 24px;text-align:center;">
                      <a href="%s" style="display:inline-block;background:#2b241c;color:#fff;text-decoration:none;padding:12px 22px;border-radius:999px;font-family:Arial,sans-serif;font-size:14px;">Verify email</a>
                    </p>
                    <p style="margin:0;font-family:Arial,sans-serif;font-size:13px;color:#6d6256;line-height:1.5;">If you did not create a Vendora account, you can ignore this message.</p>
                  </div>
                </div>
                """.formatted(name, escape(spaced), link);
    }

    private String mask(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest((value + "|" + PEPPER).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private boolean matches(String expectedHash, String value) {
        if (expectedHash == null || value == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                hash(value).getBytes(StandardCharsets.UTF_8));
    }
}
