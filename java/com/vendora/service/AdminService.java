package com.vendora.service;

import com.vendora.entity.PartnershipApplication;
import com.vendora.entity.Product;
import com.vendora.entity.ShopOrder;
import com.vendora.repository.AppUserRepository;
import com.vendora.repository.PartnershipRepository;
import com.vendora.repository.ProductRepository;
import com.vendora.repository.ShopOrderRepository;
import com.vendora.util.Values;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class AdminService {

    private final AppUserRepository users;
    private final ShopOrderRepository orders;
    private final ProductRepository products;
    private final PartnershipRepository partnerships;

    public AdminService(AppUserRepository users,
                        ShopOrderRepository orders,
                        ProductRepository products,
                        PartnershipRepository partnerships) {
        this.users = users;
        this.orders = orders;
        this.products = products;
        this.partnerships = partnerships;
    }

    public Map<String, Object> dashboardStats() {
        List<ShopOrder> allOrders = orders.findAll();
        List<Product> allProducts = products.findAll();
        List<PartnershipApplication> apps = partnerships.findAll();

        BigDecimal revenue = allOrders.stream()
                .map(ShopOrder::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("users", users.count());
        stats.put("suppliers", users.countByRole("supplier") + apps.stream()
                .filter(p -> "supplier".equals(p.getType()) && !"rejected".equals(p.getStatus())).count());
        stats.put("delivery", users.countByRole("delivery") + apps.stream()
                .filter(p -> "delivery".equals(p.getType()) && !"rejected".equals(p.getStatus())).count());
        stats.put("orders", allOrders.size());
        stats.put("revenue", revenue);
        stats.put("lowStock", allProducts.stream().filter(p -> p.getStock() < 10).count());
        return stats;
    }

    public Map<String, Object> reportsSummary() {
        List<ShopOrder> allOrders = orders.findAll();
        List<Product> allProducts = products.findAll();
        BigDecimal revenue = allOrders.stream()
                .map(ShopOrder::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long customers = users.countByRole("customer");
        BigDecimal avg = allOrders.isEmpty() ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(allOrders.size()), 2, java.math.RoundingMode.HALF_UP);

        Map<String, Integer> categoryQty = new LinkedHashMap<>();
        for (ShopOrder order : allOrders) {
            if (order.getItems() == null) continue;
            for (Map<String, Object> item : order.getItems()) {
                String productId = Values.str(item.get("productId"));
                int qty = Values.intVal(item.get("qty"));
                allProducts.stream().filter(p -> p.getId().equals(productId)).findFirst()
                        .ifPresent(p -> categoryQty.merge(p.getCategory(), qty, Integer::sum));
            }
        }

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("revenue", revenue);
        report.put("orders", allOrders.size());
        report.put("customers", customers);
        report.put("avgOrderValue", avg);
        report.put("categoryBreakdown", categoryQty);
        report.put("topSuppliers", allProducts.stream()
                .collect(Collectors.groupingBy(Product::getSupplier, Collectors.summingInt(Product::getStock)))
                .entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(5)
                .map(e -> Map.of("name", e.getKey() == null ? "" : e.getKey(), "units", e.getValue()))
                .toList());
        return report;
    }
}
