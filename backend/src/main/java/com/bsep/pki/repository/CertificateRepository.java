package com.bsep.pki.repository;

import com.bsep.pki.model.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {
    Optional<Certificate> findBySerialNumber(String serialNumber);
    List<Certificate> findByType(Certificate.CertificateType type);
    List<Certificate> findByOwnerId(Long ownerId);
    List<Certificate> findByRevokedFalse();
    List<Certificate> findByTypeIn(List<Certificate.CertificateType> types);
}
