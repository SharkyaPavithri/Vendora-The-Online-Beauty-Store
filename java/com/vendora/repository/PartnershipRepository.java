package com.vendora.repository;
import com.vendora.entity.PartnershipApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PartnershipRepository extends JpaRepository<PartnershipApplication, String> {
    List<PartnershipApplication> findAllByOrderByAppliedAtDesc();
}
