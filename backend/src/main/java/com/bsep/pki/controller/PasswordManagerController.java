package com.bsep.pki.controller;

import com.bsep.pki.dto.PasswordEntryRequest;
import com.bsep.pki.model.PasswordEntry;
import com.bsep.pki.service.PasswordManagerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/password-manager")
@RequiredArgsConstructor
public class PasswordManagerController {

    private final PasswordManagerService service;

    @PostMapping("/keys/generate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> generateKeys(Principal principal) throws Exception {
        return ResponseEntity.ok(service.generateAdminKeyPair(principal.getName()));
    }

    @GetMapping("/keys/public")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> getPublicKey(Principal principal) {
        try {
            return ResponseEntity.ok(Map.of("publicKey", service.getAdminPublicKey(principal.getName())));
        } catch (RuntimeException e) {
            return ResponseEntity.ok(Map.of("publicKey", ""));
        }
    }

    @GetMapping("/entries")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PasswordEntry>> getEntries(Principal principal) {
        return ResponseEntity.ok(service.getEntriesForAdmin(principal.getName()));
    }

    @PostMapping("/entries")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PasswordEntry> save(@Valid @RequestBody PasswordEntryRequest req,
                                               Principal principal) {
        return ResponseEntity.ok(service.saveEntry(req, principal.getName()));
    }

    @DeleteMapping("/entries/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id, Principal principal) {
        service.deleteEntry(id, principal.getName());
        return ResponseEntity.ok().build();
    }
}
