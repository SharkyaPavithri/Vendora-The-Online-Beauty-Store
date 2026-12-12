package com.vendora.repository;
import com.vendora.entity.RestockRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface RestockRequestRepository extends JpaRepository<RestockRequest, String> {
    List<RestockRequest> findAllByOrderByCreatedAtDesc();
}
