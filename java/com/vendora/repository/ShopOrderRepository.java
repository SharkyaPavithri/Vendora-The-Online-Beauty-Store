package com.vendora.repository;
import com.vendora.entity.ShopOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ShopOrderRepository extends JpaRepository<ShopOrder, String> {
    Optional<ShopOrder> findByReference(String reference);
    List<ShopOrder> findAllByOrderByCreatedAtDesc();
}
