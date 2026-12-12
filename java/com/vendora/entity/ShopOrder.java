package com.vendora.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "shop_orders")
public class ShopOrder {
    @Id @Column(length = 36) private String id;
    @Column(nullable = false, unique = true, length = 32) private String reference;
    private String customer;
    private String email;
    private String phone;
    @Column(length = 1000) private String address;
    private String paymentMethod;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "json") private List<Map<String, Object>> items = new ArrayList<>();
    @Column(precision = 12, scale = 2) private BigDecimal subtotal;
    @Column(precision = 12, scale = 2) private BigDecimal delivery;
    @Column(precision = 12, scale = 2) private BigDecimal total;
    private String status;
    @Column(length = 36) private String assignedAgentId;
    private String assignedAgentName;
    @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition = "json") private List<Map<String, Object>> tracking = new ArrayList<>();
    private Instant createdAt = Instant.now();
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getCustomer() { return customer; }
    public void setCustomer(String customer) { this.customer = customer; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public List<Map<String, Object>> getItems() { return items; }
    public void setItems(List<Map<String, Object>> items) { this.items = items; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
    public BigDecimal getDelivery() { return delivery; }
    public void setDelivery(BigDecimal delivery) { this.delivery = delivery; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getAssignedAgentId() { return assignedAgentId; }
    public void setAssignedAgentId(String assignedAgentId) { this.assignedAgentId = assignedAgentId; }
    public String getAssignedAgentName() { return assignedAgentName; }
    public void setAssignedAgentName(String assignedAgentName) { this.assignedAgentName = assignedAgentName; }
    public List<Map<String, Object>> getTracking() { return tracking; }
    public void setTracking(List<Map<String, Object>> tracking) { this.tracking = tracking; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
