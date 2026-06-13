package com.bsep.pki.service;

import com.bsep.pki.dto.PasswordEntryRequest;
import com.bsep.pki.model.AdminKeyPair;
import com.bsep.pki.model.PasswordEntry;
import com.bsep.pki.model.User;
import com.bsep.pki.repository.AdminKeyPairRepository;
import com.bsep.pki.repository.PasswordEntryRepository;
import com.bsep.pki.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordManagerService {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final PasswordEntryRepository passwordEntryRepository;
    private final AdminKeyPairRepository adminKeyPairRepository;
    private final UserRepository userRepository;

    @Transactional
    public Map<String, String> generateAdminKeyPair(String adminEmail) throws Exception {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("Admin not found"));

        if (adminKeyPairRepository.findByAdminId(admin.getId()).isPresent()) {
            throw new IllegalStateException("Admin already has a key pair. Delete existing first.");
        }

        Security.addProvider(new BouncyCastleProvider());
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA", "BC");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();

        String pubBase64 = Base64.getEncoder().encodeToString(kp.getPublic().getEncoded());
        String privBase64 = Base64.getEncoder().encodeToString(kp.getPrivate().getEncoded());

        AdminKeyPair akp = new AdminKeyPair();
        akp.setAdmin(admin);
        akp.setPublicKeyBase64(pubBase64);
        akp.setEncryptedPrivateKeyBase64(privBase64);
        adminKeyPairRepository.save(akp);

        AUDIT.info("Admin key pair generated for {}", adminEmail);

        return Map.of(
                "publicKey", pubBase64,
                "privateKey", privBase64
        );
    }

    public String getAdminPublicKey(String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        AdminKeyPair akp = adminKeyPairRepository.findByAdminId(admin.getId())
                .orElseThrow(() -> new RuntimeException("No key pair found for admin"));
        return akp.getPublicKeyBase64();
    }

    @Transactional
    public PasswordEntry saveEntry(PasswordEntryRequest req, String ownerEmail) {
        User owner = userRepository.findByEmail(ownerEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        PasswordEntry entry = new PasswordEntry();
        entry.setSiteName(req.getSiteName());
        entry.setUsername(req.getUsername());
        entry.setEncryptedPassword(req.getEncryptedPassword());
        entry.setOwner(owner);

        AUDIT.info("Password entry saved: site={}, by={}", req.getSiteName(), ownerEmail);
        return passwordEntryRepository.save(entry);
    }

    public List<PasswordEntry> getEntriesForAdmin(String adminEmail) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return passwordEntryRepository.findByOwnerId(admin.getId());
    }

    @Transactional
    public void deleteEntry(Long id, String adminEmail) {
        PasswordEntry entry = passwordEntryRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Entry not found"));
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!entry.getOwner().getId().equals(admin.getId())) {
            throw new SecurityException("Not authorized to delete this entry");
        }

        passwordEntryRepository.delete(entry);
        AUDIT.info("Password entry deleted: id={}, by={}", id, adminEmail);
    }
}
