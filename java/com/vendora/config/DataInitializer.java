package com.vendora.config;

import com.vendora.entity.AppUser;
import com.vendora.entity.PartnershipApplication;
import com.vendora.entity.Product;
import com.vendora.entity.ShopReview;
import com.vendora.entity.SupplierProduct;
import com.vendora.repository.AppUserRepository;
import com.vendora.repository.PartnershipRepository;
import com.vendora.repository.ProductRepository;
import com.vendora.repository.ShopReviewRepository;
import com.vendora.repository.SupplierProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner seed(SeedRepositories repos, BCryptPasswordEncoder enc) {
        return args -> {
            boolean staleCatalog = repos.products.count() == 0
                    || repos.products.findById("p1").map(p -> p.getDescription() == null || p.getDescription().isBlank()).orElse(true);
            if (staleCatalog) {
                repos.products.deleteAll();
                seedProducts(repos.products);
            }
            if (repos.users.count() == 0) {
                seedUsers(repos.users, enc);
            }
            patchDemoAccounts(repos.users);
            if (repos.partnerships.count() == 0) {
                seedPartnerships(repos.partnerships);
            }
            if (repos.supplierProducts.count() == 0
                    || repos.supplierProducts.findById("sp1").map(s -> !"Aura Soft Blush".equals(s.getName())).orElse(true)) {
                repos.supplierProducts.deleteAll();
                seedSupplierProducts(repos.supplierProducts);
            }
            if (repos.reviews.count() == 0) {
                seedReviews(repos.reviews);
            }
        };
    }

    private void seedProducts(ProductRepository repo) {
        repo.save(product("p1", "Aura Soft Blush", 1650, "Cosmetics", "p-blush.jpg", 36, "GlowCare", "sale",
                "A buildable dusty-rose powder blush that melts into skin for a natural flush. Talc-free, camera-ready, and easy to blend with the included brush."));
        repo.save(product("p2", "Dewdrop Vitamin C Serum", 2450, "Skincare", "p-serum.jpg", 28, "PureSkin", "new",
                "A lightweight 12% vitamin C serum that brightens dull skin and supports collagen. Use mornings under sunscreen for a glass-skin finish."));
        repo.save(product("p3", "Silk Cloud Body Cream", 1890, "Bodycare", "p-bodycream.jpg", 40, "GlowCare", null,
                "Whipped shea and squalane cream that absorbs fast without a greasy film. Vanilla-sandalwood scent. 200 ml jar."));
        repo.save(product("p4", "Amber Hair Elixir", 2100, "Haircare", "p-hairoil.jpg", 22, "BeautyHub", null,
                "A concentrated argan and camellia oil for mid-lengths and ends. Adds shine, tames frizz, and protects from heat up to 220°C."));
        repo.save(product("p5", "Fig Lip Oil", 1150, "Cosmetics", "p-lipoil.jpg", 48, "GlowCare", "new",
                "Non-sticky fig-tinted lip oil with jojoba and vitamin E. One swipe gives colour, gloss, and all-day comfort."));
        repo.save(product("p6", "Mineral Clay Mask", 1380, "Skincare", "p-mask.jpg", 30, "PureSkin", "sale",
                "Kaolin and green clay mask that draws out oil and congestion in 10 minutes. Rinse-off formula for combination and oily skin."));
        repo.save(product("p7", "Noir Lash Mascara", 1490, "Cosmetics", "p-mascara.jpg", 34, "GlowCare", null,
                "Smudge-resistant black mascara with a flexible wand for length and lift. Ophthalmologist tested. Removes with warm water."));
        repo.save(product("p8", "Nude Silk Foundation", 2650, "Cosmetics", "p-foundation.jpg", 20, "PureSkin", "new",
                "Medium-coverage liquid foundation with a natural satin finish. 24-hour wear, SPF 20, and a shade range matched for South Asian skin."));
        repo.save(product("p9", "Velvet Nude Lipstick", 1750, "Cosmetics", "p-lipstick.jpg", 42, "GlowCare", "sale",
                "A creamy satin lipstick in a universally flattering nude. One-stroke pigment, comfortable wear, and a gold refillable case."));
        repo.save(product("p10", "Bright Eye Cream", 2280, "Skincare", "p-eyecream.jpg", 18, "PureSkin", null,
                "Caffeine and peptide eye cream that de-puffs and softens fine lines. Fragrance-free. Use morning and night on the orbital bone."));
        repo.save(product("p11", "Rosewater Toner", 1280, "Skincare", "p-toner.jpg", 36, "PureSkin", null,
                "Alcohol-free rosewater and glycerin toner that calms redness and preps skin for serum. Can be misted over makeup."));
        repo.save(product("p12", "Daily Mineral SPF 50", 1980, "Skincare", "p-spf.jpg", 32, "BeautyHub", "new",
                "Lightweight zinc mineral sunscreen that leaves no white cast. Reef-conscious, sweat-resistant, and made for daily wear in Sri Lankan sun."));
    }

    private Product product(String id, String name, double price, String cat, String img, int stock, String supplier, String badge, String description) {
        Product p = new Product();
        p.setId(id);
        p.setName(name);
        p.setPrice(BigDecimal.valueOf(price));
        p.setCategory(cat);
        p.setImage(img);
        p.setStock(stock);
        p.setSupplier(supplier);
        p.setBadge(badge);
        p.setDescription(description);
        return p;
    }

    private void seedUsers(AppUserRepository repo, BCryptPasswordEncoder enc) {
        repo.save(user("u-admin", "admin@vendora.lk", "Admin User", "admin", enc.encode("admin123")));
        repo.save(user("u-supplier", "supplier@vendora.lk", "GlowCare Supplier", "supplier", enc.encode("supplier123")));
        repo.save(user("u-delivery", "delivery@vendora.lk", "Delivery Agent", "delivery", enc.encode("delivery123")));
    }

    private AppUser user(String id, String email, String name, String role, String hash) {
        AppUser u = new AppUser();
        u.setId(id);
        u.setEmail(email);
        u.setName(name);
        u.setRole(role);
        u.setPasswordHash(hash);
        u.setEmailVerified(true);
        u.setPhone("0771234567");
        u.setAddress("12 Flower Road, Colombo 07");
        return u;
    }

    private void patchDemoAccounts(AppUserRepository repo) {
        for (String email : List.of("admin@vendora.lk", "supplier@vendora.lk", "delivery@vendora.lk")) {
            repo.findByEmailIgnoreCase(email).ifPresent(u -> {
                boolean changed = false;
                if (u.getEmailVerified() == null || Boolean.FALSE.equals(u.getEmailVerified())) {
                    u.setEmailVerified(true);
                    changed = true;
                }
                if (u.getPhone() == null || u.getPhone().isBlank()) {
                    u.setPhone("0771234567");
                    changed = true;
                }
                if (u.getAddress() == null || u.getAddress().isBlank()) {
                    u.setAddress("12 Flower Road, Colombo 07");
                    changed = true;
                }
                if (changed) {
                    repo.save(u);
                }
            });
        }
    }

    private void seedReviews(ShopReviewRepository repo) {
        repo.save(review("Alice", "customer", 5, "The serum and sunscreen arrived well packed, and the site was easy to order from."));
        repo.save(review("Bob", "delivery", 4, "Routes are clear and the packaging holds up on the bike."));
        repo.save(review("Nimal", "customer", 5, "Cash on delivery was straightforward and the body cream matched the listing."));
    }

    private ShopReview review(String name, String role, int rating, String message) {
        ShopReview review = new ShopReview();
        review.setId(UUID.randomUUID().toString());
        review.setName(name);
        review.setRole(role);
        review.setRating(rating);
        review.setMessage(message);
        review.setCategory("store");
        review.setCreatedAt(Instant.now());
        return review;
    }

    private void seedPartnerships(PartnershipRepository repo) {
        PartnershipApplication p1 = new PartnershipApplication();
        p1.setId("pr1");
        p1.setName("Tharindu Silva");
        p1.setType("supplier");
        p1.setEmail("tharindu@organiclk.com");
        p1.setPhone("0771234567");
        p1.setCity("Colombo 07");
        p1.setDistrict("COLOMBO");
        p1.setStatus("pending");
        p1.setBusinessName("OrganicLK Pvt Ltd");
        p1.setDocuments(List.of("business_reg.pdf", "nic_front.jpg", "nic_back.jpg"));
        p1.setAppliedAt(Instant.parse("2026-04-20T10:00:00Z"));
        p1.setNotes("Organic skincare supplier");
        repo.save(p1);

        PartnershipApplication p2 = new PartnershipApplication();
        p2.setId("pr2");
        p2.setName("Kasun Perera");
        p2.setType("delivery");
        p2.setEmail("kasun.p@fastmove.lk");
        p2.setPhone("0719876543");
        p2.setCity("Kandy Town");
        p2.setDistrict("KANDY");
        p2.setStatus("pending");
        p2.setVehicle("Bike · WP-CAB-4521");
        p2.setDocuments(List.of("driving_license.jpg", "nic.jpg"));
        p2.setAppliedAt(Instant.parse("2026-04-21T14:30:00Z"));
        p2.setNotes("Experienced delivery rider");
        repo.save(p2);
    }

    private void seedSupplierProducts(SupplierProductRepository repo) {
        SupplierProduct sp1 = new SupplierProduct();
        sp1.setId("sp1");
        sp1.setSupplierId("u-supplier");
        sp1.setName("Aura Soft Blush");
        sp1.setSku("ASB-001");
        sp1.setPrice(BigDecimal.valueOf(1650));
        sp1.setStock(36);
        sp1.setStatus("active");
        repo.save(sp1);

        SupplierProduct sp2 = new SupplierProduct();
        sp2.setId("sp2");
        sp2.setSupplierId("u-supplier");
        sp2.setName("Dewdrop Vitamin C Serum");
        sp2.setSku("DVC-014");
        sp2.setPrice(BigDecimal.valueOf(2450));
        sp2.setStock(24);
        sp2.setStatus("active");
        repo.save(sp2);
    }

    @Component
    public static class SeedRepositories {
        final ProductRepository products;
        final AppUserRepository users;
        final PartnershipRepository partnerships;
        final SupplierProductRepository supplierProducts;
        final ShopReviewRepository reviews;

        public SeedRepositories(ProductRepository products,
                                AppUserRepository users,
                                PartnershipRepository partnerships,
                                SupplierProductRepository supplierProducts,
                                ShopReviewRepository reviews) {
            this.products = products;
            this.users = users;
            this.partnerships = partnerships;
            this.supplierProducts = supplierProducts;
            this.reviews = reviews;
        }
    }
}
