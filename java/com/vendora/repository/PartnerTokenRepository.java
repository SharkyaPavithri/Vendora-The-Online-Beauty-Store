package com.vendora.repository;
import com.vendora.entity.PartnerToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PartnerTokenRepository extends JpaRepository<PartnerToken, String> {
    Optional<PartnerToken> findByToken(String token);
}
