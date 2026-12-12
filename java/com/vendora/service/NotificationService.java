package com.vendora.service;

import com.vendora.entity.NotificationEntity;
import com.vendora.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    public void add(String role, String type, String message, String refId, String email) {
        NotificationEntity n = new NotificationEntity();
        n.setId(UUID.randomUUID().toString());
        n.setRole(role);
        n.setType(type);
        n.setMessage(message);
        n.setRefId(refId);
        n.setEmail(email);
        n.setReadFlag(false);
        n.setCreatedAt(Instant.now());
        notifications.save(n);
    }

    public List<Map<String, Object>> list(String role, String email) {
        return notifications.findByRoleOrderByCreatedAtDesc(role).stream()
                .filter(n -> {
                    if (!"customer".equals(role)) return true;
                    return n.getEmail() == null || n.getEmail().isBlank()
                            || (email != null && email.equalsIgnoreCase(n.getEmail()));
                })
                .map(this::toMap)
                .toList();
    }

    @Transactional
    public void markRead(String role) {
        notifications.findByRoleOrderByCreatedAtDesc(role).forEach(n -> {
            n.setReadFlag(true);
            notifications.save(n);
        });
    }

    private Map<String, Object> toMap(NotificationEntity n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("role", n.getRole());
        m.put("type", n.getType());
        m.put("message", n.getMessage());
        m.put("refId", n.getRefId());
        m.put("email", n.getEmail());
        m.put("read", n.isReadFlag());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
        return m;
    }
}
