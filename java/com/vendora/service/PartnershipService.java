package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.entity.PartnerToken;
import com.vendora.entity.PartnershipApplication;
import com.vendora.repository.AppUserRepository;
import com.vendora.repository.PartnerTokenRepository;
import com.vendora.repository.PartnershipRepository;
import com.vendora.security.SessionService;
import com.vendora.util.Values;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class PartnershipService {

    private final PartnershipRepository partnerships;
    private final PartnerTokenRepository tokens;
    private final AppUserRepository users;
    private final NotificationService notifications;
    private final EmailVerificationService email;
    private final SessionService sessions;
    private final BCryptPasswordEncoder passwordEncoder;

    public PartnershipService(PartnershipRepository partnerships,
                              PartnerTokenRepository tokens,
                              AppUserRepository users,
                              NotificationService notifications,
                              EmailVerificationService email,
                              SessionService sessions,
                              BCryptPasswordEncoder passwordEncoder) {
        this.partnerships = partnerships;
        this.tokens = tokens;
        this.users = users;
        this.notifications = notifications;
        this.email = email;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Map<String, Object>> list(AppUser actor) {
        if (actor == null || !"admin".equals(actor.getRole())) {
            return List.of();
        }
        return partnerships.findAllByOrderByAppliedAtDesc().stream().map(this::toMap).toList();
    }

    public Map<String, Object> submitJson(Map<String, Object> body) {
        throw new IllegalArgumentException("Use the application form and attach each required document.");
    }

    @Transactional
    public Map<String, Object> submitUpload(MultipartHttpServletRequest request) throws IOException {
        Map<String, String> fields = new LinkedHashMap<>();
        request.getParameterMap().forEach((key, values) -> fields.put(key, values.length > 0 ? values[0].trim() : ""));

        String type = fields.getOrDefault("type", "");
        if (!type.equals("supplier") && !type.equals("delivery")) {
            throw new IllegalArgumentException("Choose supplier or delivery");
        }
        requireField(fields, "name", "Full name");
        requireField(fields, "nic", "NIC number");
        requireField(fields, "email", "Email");
        requireField(fields, "phone", "Phone");
        requireField(fields, "emergencyName", "Emergency contact name");
        requireField(fields, "emergencyPhone", "Emergency phone");
        requireField(fields, "addressLine1", "Address");
        requireField(fields, "city", "City");
        requireField(fields, "province", "Province");
        requireField(fields, "district", "District");
        if (fields.get("phone").equals(fields.get("emergencyPhone"))) {
            throw new IllegalArgumentException("Emergency phone must be different from your phone");
        }
        if ("supplier".equals(type)) {
            requireField(fields, "businessName", "Business name");
            requireField(fields, "registrationNo", "Business registration number");
            requireField(fields, "bankName", "Bank name");
            requireField(fields, "accountNo", "Account number");
        } else {
            requireField(fields, "vehicleType", "Vehicle type");
            requireField(fields, "vehiclePlate", "Vehicle plate");
            requireField(fields, "licenseNo", "Driving licence number");
        }

        rejectDuplicate(type, fields.get("email"), fields.get("phone"), fields.get("nic"),
                fields.getOrDefault("registrationNo", ""));

        Map<String, String> requiredFiles = "supplier".equals(type)
                ? Map.of("nicFront", "NIC front", "nicBack", "NIC back",
                "businessRegistration", "Business registration", "productCatalog", "Product catalog")
                : Map.of("nicFront", "NIC front", "nicBack", "NIC back", "drivingLicense", "Driving licence",
                "revenueLicense", "Revenue licence", "vehiclePhoto", "Vehicle photo", "profilePhoto", "Profile photo");

        for (Map.Entry<String, String> required : requiredFiles.entrySet()) {
            MultipartFile file = request.getFile(required.getKey());
            if (file == null || file.isEmpty()) {
                throw new IllegalArgumentException("Attach " + required.getValue() + " as its own file");
            }
        }

        String id = UUID.randomUUID().toString();
        Path dir = Path.of("data", "uploads", "partnerships", id);
        Files.createDirectories(dir);
        List<String> documents = new ArrayList<>();
        for (Map.Entry<String, String> required : requiredFiles.entrySet()) {
            MultipartFile file = request.getFile(required.getKey());
            String saved = storeUpload(dir, required.getKey(), file);
            documents.add(required.getValue() + ": " + saved);
        }

        String vehicle = "";
        if ("delivery".equals(type)) {
            vehicle = fields.get("vehicleType") + " · " + fields.getOrDefault("vehicleModel", "") + " · " + fields.get("vehiclePlate");
        }

        PartnershipApplication p = new PartnershipApplication();
        p.setId(id);
        p.setName(fields.get("name"));
        p.setEmail(fields.get("email"));
        p.setPhone(fields.get("phone"));
        p.setType(type);
        p.setCity(fields.get("city"));
        p.setDistrict(fields.get("district"));
        p.setBusinessName(fields.getOrDefault("businessName", ""));
        p.setVehicle(vehicle);
        p.setNotes(fields.getOrDefault("notes", ""));
        p.setStatus("pending");
        p.setDocuments(documents);
        p.setDetails(new LinkedHashMap<>(fields));
        p.setAppliedAt(Instant.now());
        partnerships.save(p);

        notifications.add("admin", "partnership", "New " + p.getType() + " application from " + p.getName(), p.getId(), null);
        notifications.add("customer", "partnership", "Application received. We will review and email you shortly.", p.getId(), p.getEmail());
        email.deliver(p.getEmail(), "Vendora received your application",
                "<p>Hello " + Values.escapeHtml(p.getName()) + ",</p><p>Your " + Values.escapeHtml(type)
                        + " application is pending review. Open your <a href=\"http://localhost:8080/Vendora/templates/auth/inbox.html?email="
                        + Values.escapeHtml(p.getEmail()) + "\">Vendora inbox</a> if the message is not in your email yet.</p>");
        return toMap(p);
    }

    public Path partnershipFile(String id, String filename) {
        if (id == null || !id.matches("[A-Za-z0-9-]+") || filename == null || !filename.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("File not found");
        }
        Path base = Path.of("data", "uploads", "partnerships", id).toAbsolutePath().normalize();
        Path file = base.resolve(filename).normalize();
        if (!file.startsWith(base) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("File not found");
        }
        return file;
    }

    @Transactional
    public Map<String, Object> approve(String id) {
        PartnershipApplication p = partnerships.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        p.setStatus("approved");
        partnerships.save(p);

        String token = UUID.randomUUID().toString();
        PartnerToken pt = new PartnerToken();
        pt.setToken(token);
        pt.setPartnershipId(p.getId());
        pt.setEmail(p.getEmail());
        pt.setType(p.getType());
        pt.setExpiresAt(Instant.now().plusSeconds(72 * 3600));
        tokens.save(pt);

        String link = "http://localhost:8080/Vendora/templates/admin/confirm_registration.html?token=" + token;
        boolean emailed = email.deliver(p.getEmail(), "Activate your Vendora account",
                "<p>Hello " + Values.escapeHtml(p.getName()) + ",</p><p>Your " + Values.escapeHtml(p.getType())
                        + " application is approved. This link expires in 72 hours.</p><p><a href=\"" + link
                        + "\">Set your password</a></p>");
        notifications.add("admin", "partnership", "Approved " + p.getName() + ". Registration link generated.", p.getId(), null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("partnership", toMap(p));
        result.put("token", token);
        result.put("link", link);
        result.put("emailed", emailed);
        return result;
    }

    @Transactional
    public Map<String, Object> reject(String id, String reason) {
        PartnershipApplication p = partnerships.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        p.setStatus("rejected");
        p.setRejectReason(reason);
        partnerships.save(p);
        email.deliver(p.getEmail(), "Vendora application update",
                "<p>Hello " + Values.escapeHtml(p.getName()) + ",</p><p>Your application was not approved."
                        + (reason == null || reason.isBlank() ? "" : " Reason: " + Values.escapeHtml(reason)) + "</p>");
        return toMap(p);
    }

    public Optional<Map<String, Object>> validateToken(String token) {
        return tokens.findByToken(token)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .flatMap(t -> partnerships.findById(t.getPartnershipId())
                        .map(p -> {
                            Map<String, Object> m = new LinkedHashMap<>();
                            m.put("token", t.getToken());
                            m.put("email", t.getEmail());
                            m.put("type", t.getType());
                            m.put("partnershipId", t.getPartnershipId());
                            m.put("partnership", toMap(p));
                            return m;
                        }));
    }

    @Transactional
    public Map<String, Object> activate(String token, String password) {
        PartnerToken pt = tokens.findByToken(token)
                .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or expired token"));
        PartnershipApplication p = partnerships.findById(pt.getPartnershipId())
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));
        String role = "delivery".equals(p.getType()) ? "delivery" : "supplier";
        AppUser user = users.findByEmailIgnoreCase(p.getEmail()).orElseGet(AppUser::new);
        if (user.getId() == null) {
            user.setId(UUID.randomUUID().toString());
        }
        Values.requireStrongPassword(password);
        user.setEmail(p.getEmail());
        user.setName(p.getName());
        user.setRole(role);
        user.setPhone(p.getPhone());
        user.setEmailVerified(true);
        user.setPasswordHash(passwordEncoder.encode(password));
        sessions.openSession(user);
        users.save(user);
        p.setStatus("active");
        partnerships.save(p);
        tokens.delete(pt);
        Map<String, Object> session = new LinkedHashMap<>();
        session.put("id", user.getId());
        session.put("name", user.getName());
        session.put("email", user.getEmail());
        session.put("role", user.getRole());
        session.put("phone", user.getPhone());
        session.put("address", user.getAddress());
        session.put("emailVerified", true);
        session.put("token", user.getSessionToken());
        return session;
    }

    private void rejectDuplicate(String type, String emailAddr, String phone, String nic, String registrationNo) {
        for (PartnershipApplication existing : partnerships.findAll()) {
            if ("rejected".equalsIgnoreCase(existing.getStatus())) continue;
            if (emailAddr.equalsIgnoreCase(existing.getEmail()) && type.equalsIgnoreCase(existing.getType())) {
                throw new IllegalArgumentException("An application for this email is already on file.");
            }
            if (phone.equals(existing.getPhone())) {
                throw new IllegalArgumentException("An application with this phone number is already on file.");
            }
            Map<String, String> details = existing.getDetails();
            if (details == null) continue;
            if (nic.equalsIgnoreCase(details.getOrDefault("nic", ""))) {
                throw new IllegalArgumentException("An application with this NIC is already on file.");
            }
            String existingReg = details.getOrDefault("registrationNo", "");
            if (!registrationNo.isBlank() && registrationNo.equalsIgnoreCase(existingReg)) {
                throw new IllegalArgumentException("An application with this business registration number is already on file.");
            }
        }
    }

    private void requireField(Map<String, String> fields, String key, String label) {
        if (fields.getOrDefault(key, "").isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
    }

    private String storeUpload(Path dir, String key, MultipartFile file) throws IOException {
        if (file.getSize() > 5L * 1024 * 1024) {
            throw new IllegalArgumentException("Each file must be 5 MB or smaller");
        }
        String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String safe = original.replaceAll("[^A-Za-z0-9._-]", "_");
        String lower = safe.toLowerCase();
        if (!(lower.endsWith(".pdf") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))) {
            throw new IllegalArgumentException("Files must be PDF, JPG, or PNG");
        }
        String stored = key + "-" + safe;
        byte[] bytes = file.getBytes();
        if (!allowedFile(lower, bytes)) {
            throw new IllegalArgumentException("Files must be a real PDF, JPG, PNG, or WEBP");
        }
        Files.write(dir.resolve(stored), bytes);
        return stored;
    }

    private boolean allowedFile(String lowerName, byte[] bytes) {
        if (bytes == null || bytes.length < 12) return false;
        if (lowerName.endsWith(".pdf")) return bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F';
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) return (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8;
        if (lowerName.endsWith(".png")) return (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G';
        if (lowerName.endsWith(".webp")) {
            return bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        return false;
    }

    private Map<String, Object> toMap(PartnershipApplication p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("email", p.getEmail());
        m.put("phone", p.getPhone());
        m.put("type", p.getType());
        m.put("city", p.getCity());
        m.put("district", p.getDistrict());
        m.put("businessName", p.getBusinessName());
        m.put("vehicle", p.getVehicle());
        m.put("notes", p.getNotes());
        m.put("status", p.getStatus());
        m.put("rejectReason", p.getRejectReason());
        m.put("documents", p.getDocuments());
        m.put("files", partnershipFiles(p));
        m.put("details", p.getDetails());
        m.put("appliedAt", p.getAppliedAt() != null ? p.getAppliedAt().toString() : null);
        return m;
    }

    private List<Map<String, String>> partnershipFiles(PartnershipApplication p) {
        List<Map<String, String>> files = new ArrayList<>();
        if (p.getDocuments() == null) return files;
        for (String document : p.getDocuments()) {
            int split = document.lastIndexOf(": ");
            if (split < 0) continue;
            Map<String, String> file = new LinkedHashMap<>();
            file.put("label", document.substring(0, split));
            file.put("name", document.substring(split + 2));
            files.add(file);
        }
        return files;
    }
}
