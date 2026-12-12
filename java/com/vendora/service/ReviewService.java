package com.vendora.service;

import com.vendora.entity.AppUser;
import com.vendora.entity.ShopReview;
import com.vendora.exception.ForbiddenException;
import com.vendora.repository.ShopReviewRepository;
import com.vendora.util.Values;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ReviewService {

    private final ShopReviewRepository reviews;

    public ReviewService(ShopReviewRepository reviews) {
        this.reviews = reviews;
    }

    public List<Map<String, Object>> list() {
        return reviews.findAllByOrderByCreatedAtDesc().stream().map(this::toMap).toList();
    }

    @Transactional
    public Map<String, Object> add(AppUser user, Map<String, Object> body) {
        int rating = Values.intVal(body.get("rating"));
        String message = Values.str(body.get("message"));
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Select a rating from 1 to 5.");
        }
        if (message.isBlank()) {
            throw new IllegalArgumentException("Write your review.");
        }
        ShopReview review = new ShopReview();
        review.setId(UUID.randomUUID().toString());
        review.setUserId(user.getId());
        review.setName(user.getName());
        review.setRole(user.getRole());
        review.setRating(rating);
        review.setMessage(message);
        review.setCategory(Values.str(body.get("category")));
        review.setRoutineType(Values.str(body.get("routineType")));
        review.setCreatedAt(Instant.now());
        reviews.save(review);
        return toMap(review);
    }

    @Transactional
    public void delete(AppUser actor, String id) {
        ShopReview review = reviews.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Review not found."));
        boolean owner = actor.getId().equals(review.getUserId());
        if (!"admin".equals(actor.getRole()) && !owner) {
            throw new ForbiddenException("You can only delete your own review.");
        }
        reviews.delete(review);
    }

    private Map<String, Object> toMap(ShopReview review) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", review.getId());
        row.put("userId", review.getUserId());
        row.put("name", review.getName());
        row.put("role", review.getRole());
        row.put("rating", review.getRating());
        row.put("message", review.getMessage());
        row.put("category", review.getCategory());
        row.put("routineType", review.getRoutineType());
        row.put("createdAt", review.getCreatedAt() != null ? review.getCreatedAt().toString() : null);
        return row;
    }
}
