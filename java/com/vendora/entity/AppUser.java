package com.vendora.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {
    @Id @Column(length = 36) private String id;
    @Column(nullable = false, unique = true) private String email;
    @Column(nullable = false) private String passwordHash;
    @Column(nullable = false) private String name;
    @Column(nullable = false, length = 32) private String role;
    private String phone;
    @Column(length = 500) private String address;
    private Boolean emailVerified;
    @Column(length = 64) private String verificationCodeHash;
    @Column(length = 64, unique = true) private String verificationTokenHash;
    private Instant verificationExpiresAt;
    private Instant verificationSentAt;
    private Integer verificationAttempts;
    @Lob @Column(columnDefinition = "TEXT") private String verificationPreview;
    @Column(length = 64) private String passwordResetHash;
    private Instant passwordResetExpiresAt;
    private Instant passwordResetSentAt;
    private Integer passwordResetAttempts;
    @Column(length = 6) private String passwordResetPreview;
    private Integer failedLoginAttempts;
    private Instant lockedUntil;
    private Instant sessionExpiresAt;
    @Column(length = 32) private String language;
    @Column(length = 32) private String notificationPreference;
    private Boolean marketingOffers;
    @Column(length = 64, unique = true) private String sessionToken;
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Boolean getEmailVerified() { return emailVerified; }
    public void setEmailVerified(Boolean emailVerified) { this.emailVerified = emailVerified; }
    public String getVerificationCodeHash() { return verificationCodeHash; }
    public void setVerificationCodeHash(String verificationCodeHash) { this.verificationCodeHash = verificationCodeHash; }
    public String getVerificationTokenHash() { return verificationTokenHash; }
    public void setVerificationTokenHash(String verificationTokenHash) { this.verificationTokenHash = verificationTokenHash; }
    public Instant getVerificationExpiresAt() { return verificationExpiresAt; }
    public void setVerificationExpiresAt(Instant verificationExpiresAt) { this.verificationExpiresAt = verificationExpiresAt; }
    public Instant getVerificationSentAt() { return verificationSentAt; }
    public void setVerificationSentAt(Instant verificationSentAt) { this.verificationSentAt = verificationSentAt; }
    public Integer getVerificationAttempts() { return verificationAttempts; }
    public void setVerificationAttempts(Integer verificationAttempts) { this.verificationAttempts = verificationAttempts; }
    public String getVerificationPreview() { return verificationPreview; }
    public void setVerificationPreview(String verificationPreview) { this.verificationPreview = verificationPreview; }
    public String getPasswordResetHash() { return passwordResetHash; }
    public void setPasswordResetHash(String passwordResetHash) { this.passwordResetHash = passwordResetHash; }
    public Instant getPasswordResetExpiresAt() { return passwordResetExpiresAt; }
    public void setPasswordResetExpiresAt(Instant passwordResetExpiresAt) { this.passwordResetExpiresAt = passwordResetExpiresAt; }
    public Instant getPasswordResetSentAt() { return passwordResetSentAt; }
    public void setPasswordResetSentAt(Instant passwordResetSentAt) { this.passwordResetSentAt = passwordResetSentAt; }
    public Integer getPasswordResetAttempts() { return passwordResetAttempts; }
    public void setPasswordResetAttempts(Integer passwordResetAttempts) { this.passwordResetAttempts = passwordResetAttempts; }
    public String getPasswordResetPreview() { return passwordResetPreview; }
    public void setPasswordResetPreview(String passwordResetPreview) { this.passwordResetPreview = passwordResetPreview; }
    public Integer getFailedLoginAttempts() { return failedLoginAttempts; }
    public void setFailedLoginAttempts(Integer failedLoginAttempts) { this.failedLoginAttempts = failedLoginAttempts; }
    public Instant getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }
    public Instant getSessionExpiresAt() { return sessionExpiresAt; }
    public void setSessionExpiresAt(Instant sessionExpiresAt) { this.sessionExpiresAt = sessionExpiresAt; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getNotificationPreference() { return notificationPreference; }
    public void setNotificationPreference(String notificationPreference) { this.notificationPreference = notificationPreference; }
    public Boolean getMarketingOffers() { return marketingOffers; }
    public void setMarketingOffers(Boolean marketingOffers) { this.marketingOffers = marketingOffers; }
    public String getSessionToken() { return sessionToken; }
    public void setSessionToken(String sessionToken) { this.sessionToken = sessionToken; }
}
