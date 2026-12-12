package com.vendora.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "partner_tokens")
public class PartnerToken {
    @Id @Column(length = 64) private String token;
    @Column(nullable = false, length = 36) private String partnershipId;
    private String email;
    private String type;
    private Instant expiresAt;
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getPartnershipId() { return partnershipId; }
    public void setPartnershipId(String partnershipId) { this.partnershipId = partnershipId; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
