package com.vendora.service;

import com.vendora.entity.Product;
import com.vendora.repository.ProductRepository;
import com.vendora.util.Values;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class CatalogService {

    private final ProductRepository products;

    public CatalogService(ProductRepository products) {
        this.products = products;
    }

    public List<Map<String, Object>> list() {
        return products.findAll().stream().map(this::toMap).toList();
    }

    public Optional<Map<String, Object>> get(String id) {
        return products.findById(id).map(this::toMap);
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body) {
        String name = Values.str(body.get("name"));
        if (name.isBlank()) {
            throw new IllegalArgumentException("Product name is required");
        }
        BigDecimal price = Values.decimal(body.get("price"));
        if (price.signum() < 0) {
            throw new IllegalArgumentException("Price cannot be negative");
        }
        int stock = Values.intVal(body.get("stock"));
        if (stock < 0) {
            throw new IllegalArgumentException("Stock cannot be negative");
        }
        Product p = new Product();
        p.setId(UUID.randomUUID().toString());
        p.setName(name);
        p.setPrice(price);
        p.setCategory(Values.str(body.getOrDefault("category", "Skincare")));
        p.setImage(Values.str(body.getOrDefault("image", "p-serum.jpg")));
        p.setStock(stock);
        p.setSupplier(Values.str(body.getOrDefault("supplier", "Vendora")));
        p.setDescription(Values.str(body.get("description")));
        String badge = Values.str(body.get("badge"));
        p.setBadge(badge.isBlank() ? null : badge);
        products.save(p);
        return toMap(p);
    }

    @Transactional
    public Map<String, Object> update(String id, Map<String, Object> body) {
        Product p = products.findById(id).orElseThrow(() -> new IllegalArgumentException("Product not found"));
        if (body.containsKey("name")) {
            String name = Values.str(body.get("name"));
            if (name.isBlank()) throw new IllegalArgumentException("Product name is required");
            p.setName(name);
        }
        if (body.containsKey("price")) {
            BigDecimal price = Values.decimal(body.get("price"));
            if (price.signum() < 0) throw new IllegalArgumentException("Price cannot be negative");
            p.setPrice(price);
        }
        if (body.containsKey("stock")) {
            int stock = Values.intVal(body.get("stock"));
            if (stock < 0) throw new IllegalArgumentException("Stock cannot be negative");
            p.setStock(stock);
        }
        if (body.containsKey("category")) p.setCategory(Values.str(body.get("category")));
        if (body.containsKey("image")) p.setImage(Values.str(body.get("image")));
        if (body.containsKey("supplier")) p.setSupplier(Values.str(body.get("supplier")));
        if (body.containsKey("description")) p.setDescription(Values.str(body.get("description")));
        if (body.containsKey("badge")) {
            String badge = Values.str(body.get("badge"));
            p.setBadge(badge.isBlank() ? null : badge);
        }
        products.save(p);
        return toMap(p);
    }

    @Transactional
    public void delete(String id) {
        if (!products.existsById(id)) {
            throw new IllegalArgumentException("Product not found");
        }
        products.deleteById(id);
    }

    public Map<String, Object> toMap(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("name", p.getName());
        m.put("price", p.getPrice());
        m.put("category", p.getCategory());
        m.put("image", p.getImage());
        m.put("stock", p.getStock());
        m.put("supplier", p.getSupplier());
        m.put("badge", p.getBadge());
        m.put("description", p.getDescription());
        return m;
    }
}
