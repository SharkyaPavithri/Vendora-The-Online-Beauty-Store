package com.vendora.repository;
import com.vendora.entity.StoreMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface StoreMessageRepository extends JpaRepository<StoreMessage, String> {
    List<StoreMessage> findByRecipientIgnoreCaseOrderByCreatedAtDesc(String recipient);
}
