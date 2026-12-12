package com.vendora.repository;
import com.vendora.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface AppUserRepository extends JpaRepository<AppUser, String> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    Optional<AppUser> findByVerificationTokenHash(String verificationTokenHash);
    Optional<AppUser> findBySessionToken(String sessionToken);
    long countByRole(String role);
}
