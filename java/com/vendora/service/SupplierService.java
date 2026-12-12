package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.entity.PurchaseOrder;
import com.vendora.entity.RestockRequest;
import com.vendora.entity.SupplierProduct;
import com.vendora.repository.PurchaseOrderRepository;
import com.vendora.repository.RestockRequestRepository;
import com.vendora.repository.SupplierProductRepository;
import com.vendora.util.Values;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SupplierService {

    private final SupplierProductRepository supplierProducts;
    private final RestockRequestRepository restocks;
    private final PurchaseOrderRepository purchaseOrders;
    private final NotificationService notifications;

    public SupplierService(SupplierProductRepository supplierProducts,
                           RestockRequestRepository restocks,
                           PurchaseOrderRepository purchaseOrders,
                           NotificationService notifications) {
        this.supplierProducts = supplierProducts;
        this.restocks = restocks;
        this.purchaseOrders = purchaseOrders;
        this.notifications = notifications;
    }

    public List<Map<String, Object>> listProducts(AppUser actor) {
        return supplierProducts.findAll().stream()
                .filter(p -> actor == null || "admin".equals(actor.getRole()) || owns(actor, p))
                .map(this::productToMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> addProduct(AppUser actor, Map<String, Object> body) {
        SupplierProduct sp = new SupplierProduct();
        sp.setId(UUID.randomUUID().toString());
        sp.setSupplierId(actor != null && "supplier".equals(actor.getRole())
                ? actor.getId()
                : Values.str(body.getOrDefault("supplierId", actor != null ? actor.getId() : "supplier-demo")));
        sp.setName(Values.str(body.get("name")));
        sp.setSku(Values.str(body.get("sku")));
        sp.setPrice(Values.decimal(body.get("price")));
        sp.setStock(Values.intVal(body.get("stock")));
        sp.setStatus("active");
        supplierProducts.save(sp);
        notifications.add("admin", "product", "Supplier added product: " + sp.getName(), sp.getId(), null);
        return productToMap(sp);
    }

    public List<Map<String, Object>> listRestock() {
        return restocks.findAllByOrderByCreatedAtDesc().stream().map(this::restockToMap).toList();
    }

    @Transactional
    public Map<String, Object> submitRestock(Map<String, Object> body) {
        RestockRequest r = new RestockRequest();
        r.setId(UUID.randomUUID().toString());
        r.setProductName(Values.str(body.get("productName")));
        r.setQuantity(Values.intVal(body.get("quantity")));
        r.setDestination(Values.str(body.getOrDefault("destination", "Main Warehouse")));
        r.setStatus("pending");
        r.setCreatedAt(Instant.now());
        restocks.save(r);
        notifications.add("admin", "restock", "Restock request: " + r.getProductName() + " × " + r.getQuantity(), r.getId(), null);
        notifications.add("delivery", "restock", "New restock delivery needed: " + r.getProductName(), r.getId(), null);
        return restockToMap(r);
    }

    public List<Map<String, Object>> listPurchaseOrders() {
        return purchaseOrders.findAllByOrderByCreatedAtDesc().stream().map(this::purchaseToMap).toList();
    }

    @Transactional
    public Map<String, Object> createPurchaseOrder(Map<String, Object> body) {
        PurchaseOrder po = new PurchaseOrder();
        po.setId(UUID.randomUUID().toString());
        po.setReference(Values.generateRef("PO"));
        po.setProductName(Values.str(body.get("productName")));
        po.setQuantity(Values.intVal(body.get("quantity")));
        po.setSupplier(Values.str(body.get("supplier")));
        po.setTotal(Values.decimal(body.get("total")));
        po.setStatus("pending");
        po.setCreatedAt(Instant.now());
        purchaseOrders.save(po);
        notifications.add("supplier", "purchase", "Admin purchase order " + po.getReference() + " — " + po.getProductName(), po.getId(), null);
        return purchaseToMap(po);
    }

    private boolean owns(AppUser actor, SupplierProduct p) {
        if (actor == null || p.getSupplierId() == null) return false;
        return p.getSupplierId().equals(actor.getId())
                || p.getSupplierId().equalsIgnoreCase(actor.getEmail())
                || ("u-supplier".equals(actor.getId()) && "supplier-demo".equals(p.getSupplierId()));
    }

    private Map<String, Object> productToMap(SupplierProduct sp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", sp.getId());
        m.put("supplierId", sp.getSupplierId());
        m.put("name", sp.getName());
        m.put("sku", sp.getSku());
        m.put("price", sp.getPrice());
        m.put("stock", sp.getStock());
        m.put("status", sp.getStatus());
        return m;
    }

    private Map<String, Object> restockToMap(RestockRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("productName", r.getProductName());
        m.put("quantity", r.getQuantity());
        m.put("destination", r.getDestination());
        m.put("status", r.getStatus());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> purchaseToMap(PurchaseOrder po) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", po.getId());
        m.put("reference", po.getReference());
        m.put("productName", po.getProductName());
        m.put("quantity", po.getQuantity());
        m.put("supplier", po.getSupplier());
        m.put("total", po.getTotal());
        m.put("status", po.getStatus());
        m.put("createdAt", po.getCreatedAt() != null ? po.getCreatedAt().toString() : null);
        return m;
    }
}
