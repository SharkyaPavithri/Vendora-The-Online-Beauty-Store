package com.vendora.controller;

import com.vendora.entity.AppUser;
import com.vendora.exception.ForbiddenException;
import com.vendora.security.SessionService;
import com.vendora.service.AdminService;
import com.vendora.service.AuthService;
import com.vendora.service.CatalogService;
import com.vendora.service.EmailVerificationService;
import com.vendora.service.NotificationService;
import com.vendora.service.OrderService;
import com.vendora.service.PartnershipService;
import com.vendora.service.ReviewService;
import com.vendora.service.SupplierService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class StoreApiController {

    private final SessionService sessions;
    private final CatalogService catalog;
    private final AuthService auth;
    private final EmailVerificationService mail;
    private final OrderService orders;
    private final PartnershipService partnerships;
    private final ReviewService reviews;
    private final NotificationService notifications;
    private final SupplierService supplier;
    private final AdminService admin;

    public StoreApiController(SessionService sessions,
                              CatalogService catalog,
                              AuthService auth,
                              EmailVerificationService mail,
                              OrderService orders,
                              PartnershipService partnerships,
                              ReviewService reviews,
                              NotificationService notifications,
                              SupplierService supplier,
                              AdminService admin) {
        this.sessions = sessions;
        this.catalog = catalog;
        this.auth = auth;
        this.mail = mail;
        this.orders = orders;
        this.partnerships = partnerships;
        this.reviews = reviews;
        this.notifications = notifications;
        this.supplier = supplier;
        this.admin = admin;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok", "service", "vendora");
    }

    @GetMapping("/products")
    public List<Map<String, Object>> products() {
        return catalog.list();
    }

    @GetMapping("/products/{id}")
    public ResponseEntity<Map<String, Object>> product(@PathVariable String id) {
        return catalog.get(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/products")
    public ResponseEntity<Map<String, Object>> createProduct(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(catalog.create(body));
    }

    @PutMapping("/products/{id}")
    public Map<String, Object> updateProduct(@PathVariable String id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        return catalog.update(id, body);
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable String id, HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        catalog.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/auth/login")
    public Map<String, Object> login(@RequestBody Map<String, String> body) {
        return auth.login(body.get("email"), body.get("password"));
    }

    @PostMapping("/auth/register/customer")
    public Map<String, Object> register(@RequestBody Map<String, Object> body) {
        return auth.registerCustomer(body);
    }

    @GetMapping("/auth/verification")
    public Map<String, Object> verificationStatus(@RequestParam String email) {
        return mail.status(email);
    }

    @PostMapping("/auth/verify-email")
    public Map<String, Object> verifyEmail(@RequestBody Map<String, String> body) {
        return mail.verifyCode(body.get("email"), body.get("code"));
    }

    @PostMapping("/auth/resend-verification")
    public Map<String, Object> resendVerification(@RequestBody Map<String, String> body) {
        return mail.issueForEmail(body.get("email"));
    }

    @PostMapping("/auth/forgot-password")
    public Map<String, Object> forgotPassword(@RequestBody Map<String, String> body) {
        return auth.requestPasswordReset(body.get("email"));
    }

    @PostMapping("/auth/reset-password")
    public Map<String, Object> resetPassword(@RequestBody Map<String, String> body) {
        return auth.resetPassword(body.get("email"), body.get("code"), body.get("password"));
    }

    @PostMapping("/auth/change-password")
    public Map<String, Object> changePassword(@RequestBody Map<String, String> body) {
        return auth.changePassword(body.get("email"), body.get("currentPassword"), body.get("newPassword"));
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        auth.logout(sessions.token(null, request));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/auth/verify-email/link")
    public ResponseEntity<Void> verifyEmailLink(@RequestParam(required = false) String token) {
        boolean verified = mail.verifyToken(token);
        String target = verified
                ? "/Vendora/templates/auth/login.html?verified=1"
                : "/Vendora/templates/auth/verify_email.html?error=expired";
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(target)).build();
    }

    @GetMapping("/orders")
    public List<Map<String, Object>> listOrders(HttpServletRequest request) {
        return orders.list(sessions.optionalUser(sessions.token(null, request)));
    }

    @GetMapping("/orders/{reference}")
    public ResponseEntity<Map<String, Object>> order(@PathVariable String reference) {
        return orders.getByReference(reference).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/orders")
    public ResponseEntity<Map<String, Object>> createOrder(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessions.requireUser(sessions.token(null, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(orders.create(body));
    }

    @PutMapping("/orders/{reference}/status")
    public Map<String, Object> updateOrderStatus(@PathVariable String reference,
                                                 @RequestBody Map<String, String> body,
                                                 HttpServletRequest request) {
        AppUser actor = sessions.requireUser(sessions.token(null, request));
        return orders.updateStatus(actor, reference, body.get("status"));
    }

    @PutMapping("/orders/{reference}/assign")
    public Map<String, Object> assignOrder(@PathVariable String reference,
                                           @RequestBody Map<String, String> body,
                                           HttpServletRequest request) {
        AppUser actor = sessions.requireAdmin(sessions.token(null, request));
        return orders.assignAgent(actor, reference, body.get("agentId"));
    }

    @GetMapping("/partnerships")
    public List<Map<String, Object>> listPartnerships(HttpServletRequest request) {
        return partnerships.list(sessions.optionalUser(sessions.token(null, request)));
    }

    @PostMapping(value = "/partnerships", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> submitPartnership(@RequestBody Map<String, Object> body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(partnerships.submitJson(body));
    }

    @PostMapping(value = "/partnerships", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitPartnershipUpload(MultipartHttpServletRequest request) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED).body(partnerships.submitUpload(request));
    }

    @GetMapping("/partnerships/{id}/files/{filename}")
    public ResponseEntity<byte[]> partnershipFile(@PathVariable String id,
                                                  @PathVariable String filename,
                                                  @RequestParam(required = false) String access,
                                                  HttpServletRequest request) throws IOException {
        sessions.requireAdmin(sessions.token(access, request));
        Path path = partnerships.partnershipFile(id, filename);
        String name = path.getFileName().toString().toLowerCase();
        MediaType type = name.endsWith(".pdf") ? MediaType.APPLICATION_PDF
                : name.endsWith(".png") ? MediaType.IMAGE_PNG
                : name.endsWith(".webp") ? MediaType.parseMediaType("image/webp")
                : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(Files.readAllBytes(path));
    }

    @PostMapping("/partnerships/{id}/approve")
    public Map<String, Object> approve(@PathVariable String id, HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        return partnerships.approve(id);
    }

    @PostMapping("/partnerships/{id}/reject")
    public Map<String, Object> reject(@PathVariable String id,
                                      @RequestBody(required = false) Map<String, String> body,
                                      HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        String reason = body != null ? body.getOrDefault("reason", "") : "";
        return partnerships.reject(id, reason);
    }

    @GetMapping("/partnerships/token/{token}")
    public ResponseEntity<Map<String, Object>> validateToken(@PathVariable String token) {
        return partnerships.validateToken(token).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/partnerships/activate")
    public Map<String, Object> activate(@RequestBody Map<String, String> body) {
        return partnerships.activate(body.get("token"), body.get("password"));
    }

    @GetMapping("/reviews")
    public List<Map<String, Object>> listReviews() {
        return reviews.list();
    }

    @PostMapping("/reviews")
    public ResponseEntity<Map<String, Object>> addReview(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        AppUser user = sessions.requireUser(sessions.token(null, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(reviews.add(user, body));
    }

    @DeleteMapping("/reviews/{id}")
    public ResponseEntity<Void> deleteReview(@PathVariable String id, HttpServletRequest request) {
        reviews.delete(sessions.requireUser(sessions.token(null, request)), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/messages")
    public List<Map<String, Object>> messages(@RequestParam String email) {
        return mail.inbox(email);
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> listNotifications(@RequestParam String role,
                                                       @RequestParam(required = false) String email,
                                                       HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || (!"admin".equals(actor.getRole()) && !actor.getRole().equals(role))) {
            return List.of();
        }
        return notifications.list(role, email);
    }

    @PostMapping("/notifications/read")
    public ResponseEntity<Void> markRead(@RequestParam String role, HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor != null && ("admin".equals(actor.getRole()) || actor.getRole().equals(role))) {
            notifications.markRead(role);
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/supplier/products")
    public List<Map<String, Object>> supplierProducts(HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || !(actor.getRole().equals("admin") || actor.getRole().equals("supplier"))) {
            return List.of();
        }
        return supplier.listProducts(actor);
    }

    @PostMapping("/supplier/products")
    public ResponseEntity<Map<String, Object>> addSupplierProduct(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        AppUser actor = sessions.requireRole(sessions.token(null, request), "admin", "supplier");
        return ResponseEntity.status(HttpStatus.CREATED).body(supplier.addProduct(actor, body));
    }

    @GetMapping("/supplier/restock")
    public List<Map<String, Object>> restockRequests(HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || !(actor.getRole().equals("admin") || actor.getRole().equals("supplier") || actor.getRole().equals("delivery"))) {
            return List.of();
        }
        return supplier.listRestock();
    }

    @PostMapping("/supplier/restock")
    public ResponseEntity<Map<String, Object>> submitRestock(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessions.requireRole(sessions.token(null, request), "supplier", "admin");
        return ResponseEntity.status(HttpStatus.CREATED).body(supplier.submitRestock(body));
    }

    @GetMapping("/admin/purchase-orders")
    public List<Map<String, Object>> purchaseOrders(HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || !"admin".equals(actor.getRole())) {
            return List.of();
        }
        return supplier.listPurchaseOrders();
    }

    @PostMapping("/admin/purchase-orders")
    public ResponseEntity<Map<String, Object>> createPurchaseOrder(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(supplier.createPurchaseOrder(body));
    }

    @GetMapping("/admin/stats")
    public Map<String, Object> stats(HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || !"admin".equals(actor.getRole())) {
            return Map.of();
        }
        return admin.dashboardStats();
    }

    @GetMapping("/admin/reports")
    public Map<String, Object> reports(HttpServletRequest request) {
        sessions.requireAdmin(sessions.token(null, request));
        return admin.reportsSummary();
    }

    @GetMapping("/users")
    public List<Map<String, Object>> users(HttpServletRequest request) {
        return auth.listUsers(sessions.optionalUser(sessions.token(null, request)));
    }

    @GetMapping("/users/{id}")
    public ResponseEntity<?> user(@PathVariable String id, HttpServletRequest request) {
        AppUser actor = sessions.optionalUser(sessions.token(null, request));
        if (actor == null || (!"admin".equals(actor.getRole()) && !actor.getId().equals(id))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Sign in to continue."));
        }
        return auth.getUserById(id)
                .map(body -> ResponseEntity.ok((Object) body))
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable String id, @RequestBody Map<String, Object> body, HttpServletRequest request) {
        AppUser actor = sessions.requireUser(sessions.token(null, request));
        if (!"admin".equals(actor.getRole()) && !actor.getId().equals(id)) {
            throw new ForbiddenException("You can only update your own account.");
        }
        return auth.updateUser(id, body);
    }
}
