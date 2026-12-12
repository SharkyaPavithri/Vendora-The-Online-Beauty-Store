package com.vendora.repository;
import com.vendora.entity.ShopReview;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ShopReviewRepository extends JpaRepository<ShopReview, String> {
    List<ShopReview> findAllByOrderByCreatedAtDesc();
}
