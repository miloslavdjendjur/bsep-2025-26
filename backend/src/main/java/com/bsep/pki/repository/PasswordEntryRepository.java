package com.bsep.pki.repository;

import com.bsep.pki.model.PasswordEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PasswordEntryRepository extends JpaRepository<PasswordEntry, Long> {
    List<PasswordEntry> findByOwnerId(Long ownerId);
}
