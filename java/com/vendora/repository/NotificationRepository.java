package com.vendora.repository;
import com.vendora.entity.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface NotificationRepository extends JpaRepository<NotificationEntity, String> {
    List<NotificationEntity> findByRoleOrderByCreatedAtDesc(String role);
}
