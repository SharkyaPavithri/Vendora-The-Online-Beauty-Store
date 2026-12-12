package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.entity.Product;
import com.vendora.entity.ShopOrder;
import com.vendora.exception.ForbiddenException;
import com.vendora.repository.AppUserRepository;
import com.vendora.repository.ProductRepository;
import com.vendora.repository.ShopOrderRepository;
import com.vendora.util.Values;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class OrderService {

    private final ShopOrderRepository orders;
    private final ProductRepository products;
    private final AppUserRepository users;
    private final NotificationService notifications;
    private final EmailVerificationService email;

    @Value("${vendora.delivery-fee:350}")
    private BigDecimal deliveryFee;

    public OrderService(ShopOrderRepository orders,
                        ProductRepository products,
                        AppUserRepository users,
                        NotificationService notifications,
                        EmailVerificationService email) {
        this.orders = orders;
        this.products = products;
        this.users = users;
        this.notifications = notifications;
        this.email = email;
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        List<Map<String, Object>> priced = new ArrayList<>();
        for (Map<String, Object> item : items) {
            String productId = Values.str(item.get("productId"));
            int qty = Values.intVal(item.get("qty"));
            if (qty < 1) {
                throw new IllegalArgumentException("Quantity must be at least 1");
            }
            Product product = products.findById(productId)
                    .orElseThrow(() -> new IllegalArgumentException("A product in the cart is no longer available"));
            if (qty > product.getStock()) {
                throw new IllegalArgumentException(product.getName() + " only has " + product.getStock() + " in stock");
            }
            BigDecimal price = product.getPrice() == null ? BigDecimal.ZERO : product.getPrice();
            subtotal = subtotal.add(price.multiply(BigDecimal.valueOf(qty)));
            product.setStock(product.getStock() - qty);
            products.save(product);
            Map<String, Object> line = new LinkedHashMap<>();
            line.put("productId", product.getId());
            line.put("name", product.getName());
            line.put("price", price);
            line.put("qty", qty);
            line.put("image", product.getImage());
            priced.add(line);
        }

        String payment = Values.str(body.get("paymentMethod"));
        boolean cash = "cod".equals(payment);
        if ("card".equals(payment)) {
            String last4 = Values.str(body.get("cardLast4"));
            String brand = Values.str(body.get("cardBrand"));
            if (!last4.matches("\\d{4}")) {
                throw new IllegalArgumentException("Enter a valid card number");
            }
            payment = (brand.isBlank() ? "Card" : brand) + " ···· " + last4;
        } else if (!"cod".equals(payment)) {
            throw new IllegalArgumentException("Choose card or cash on delivery");
        }

        ShopOrder order = new ShopOrder();
        order.setId(UUID.randomUUID().toString());
        order.setReference(Values.generateRef("VND"));
        order.setCustomer(Values.str(body.get("customer")));
        order.setEmail(Values.str(body.get("email")));
        order.setPhone(Values.str(body.get("phone")));
        order.setAddress(Values.str(body.get("address")));
        order.setItems(priced);
        BigDecimal fee = priced.isEmpty() ? BigDecimal.ZERO : deliveryFee;
        order.setSubtotal(subtotal);
        order.setDelivery(fee);
        order.setTotal(subtotal.add(fee));
        order.setPaymentMethod(payment);
        order.setStatus(cash ? "pending" : "confirmed");
        order.setTracking(defaultTracking());
        order.setCreatedAt(Instant.now());
        orders.save(order);

        notifications.add("admin", "order", "New order " + order.getReference() + " — Rs. " + order.getTotal(), order.getId(), null);
        notifications.add("customer", "order", "Order " + order.getReference() + " confirmed. Track your delivery anytime.", order.getId(), order.getEmail());
        if (!order.getEmail().isBlank()) {
            email.deliver(order.getEmail(), "Vendora order " + order.getReference(),
                    "<p>Hello " + Values.escapeHtml(order.getCustomer()) + ",</p><p>We received your order <strong>"
                            + order.getReference() + "</strong>. Total Rs. " + order.getTotal() + " (" + Values.escapeHtml(payment) + ").</p>"
                            + "<p><a href=\"http://localhost:8080/Vendora/templates/guest/tracking.html?ref=" + order.getReference()
                            + "\">Track this order</a></p>");
        }
        return toMap(order);
    }

    public List<Map<String, Object>> list(AppUser actor) {
        if (actor == null) {
            return List.of();
        }
        return orders.findAllByOrderByCreatedAtDesc().stream()
                .filter(order -> {
                    if ("admin".equals(actor.getRole())) return true;
                    if ("delivery".equals(actor.getRole())) {
                        return actor.getId() != null && actor.getId().equals(order.getAssignedAgentId());
                    }
                    return actor.getEmail() != null && actor.getEmail().equalsIgnoreCase(order.getEmail());
                })
                .map(this::toMap)
                .toList();
    }

    public Optional<Map<String, Object>> getByReference(String reference) {
        return orders.findByReference(reference).map(this::toMap);
    }

    @Transactional
    public Map<String, Object> updateStatus(AppUser actor, String reference, String status) {
        if (actor == null || !("admin".equals(actor.getRole()) || "delivery".equals(actor.getRole()))) {
            throw new ForbiddenException("Delivery access is required.");
        }
        ShopOrder order = orders.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        if ("delivery".equals(actor.getRole())
                && (order.getAssignedAgentId() == null || !order.getAssignedAgentId().equals(actor.getId()))) {
            throw new ForbiddenException("This delivery is not assigned to you.");
        }
        String next = status == null ? "" : status.trim().toLowerCase();
        if (!List.of("pending", "confirmed", "packed", "shipped", "delivered").contains(next)) {
            throw new IllegalArgumentException("Unknown order status");
        }
        order.setStatus(next);
        List<Map<String, Object>> tracking = order.getTracking() == null ? defaultTracking() : new ArrayList<>(order.getTracking());
        for (Map<String, Object> step : tracking) {
            String key = String.valueOf(step.get("step"));
            boolean done = switch (next) {
                case "packed" -> "placed".equals(key) || "packed".equals(key);
                case "shipped" -> !"delivered".equals(key);
                case "delivered" -> true;
                default -> "placed".equals(key);
            };
            step.put("done", done);
            if (done && step.get("at") == null) {
                step.put("at", Instant.now().toString());
            }
        }
        order.setTracking(tracking);
        orders.save(order);
        notifications.add("customer", "order", "Order " + order.getReference() + " is now " + next + ".", order.getId(), order.getEmail());
        return toMap(order);
    }

    @Transactional
    public Map<String, Object> assignAgent(AppUser admin, String reference, String agentId) {
        if (admin == null || !"admin".equals(admin.getRole())) {
            throw new ForbiddenException("Admin access is required.");
        }
        ShopOrder order = orders.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        AppUser agent = users.findById(Values.str(agentId))
                .orElseThrow(() -> new IllegalArgumentException("Delivery agent not found"));
        if (!"delivery".equals(agent.getRole())) {
            throw new IllegalArgumentException("Select a delivery agent");
        }
        order.setAssignedAgentId(agent.getId());
        order.setAssignedAgentName(agent.getName());
        if ("pending".equals(order.getStatus()) || "confirmed".equals(order.getStatus())) {
            order.setStatus("packed");
        }
        orders.save(order);
        notifications.add("delivery", "order", "New assignment " + order.getReference() + " to " + order.getAddress(),
                order.getId(), agent.getEmail());
        notifications.add("customer", "order", "A courier was assigned to order " + order.getReference() + ".",
                order.getId(), order.getEmail());
        return toMap(order);
    }

    public Map<String, Object> toMap(ShopOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("reference", o.getReference());
        m.put("customer", o.getCustomer());
        m.put("email", o.getEmail());
        m.put("phone", o.getPhone());
        m.put("address", o.getAddress());
        m.put("paymentMethod", o.getPaymentMethod());
        m.put("items", o.getItems());
        m.put("subtotal", o.getSubtotal());
        m.put("delivery", o.getDelivery());
        m.put("total", o.getTotal());
        m.put("status", o.getStatus());
        m.put("assignedAgentId", o.getAssignedAgentId());
        m.put("assignedAgentName", o.getAssignedAgentName());
        m.put("tracking", o.getTracking());
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : null);
        return m;
    }

    private List<Map<String, Object>> defaultTracking() {
        List<Map<String, Object>> steps = new ArrayList<>();
        steps.add(step("placed", "Order Placed", true, Instant.now().toString()));
        steps.add(step("packed", "Packed", false, null));
        steps.add(step("shipped", "Out for Delivery", false, null));
        steps.add(step("delivered", "Delivered", false, null));
        return steps;
    }

    private Map<String, Object> step(String key, String label, boolean done, String at) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("step", key);
        m.put("label", label);
        m.put("done", done);
        if (at != null) m.put("at", at);
        return m;
    }
}
