package com.bsep.pki.repository;

import com.bsep.pki.model.AdminKeyPair;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminKeyPairRepository extends JpaRepository<AdminKeyPair, Long> {
    Optional<AdminKeyPair> findByAdminId(Long adminId);
}
