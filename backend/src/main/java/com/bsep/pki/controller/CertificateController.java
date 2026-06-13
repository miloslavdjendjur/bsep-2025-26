package com.bsep.pki.controller;

import com.bsep.pki.dto.CertificateRequest;
import com.bsep.pki.dto.CertificateResponse;
import com.bsep.pki.service.CertificateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService certService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CertificateResponse> issue(@Valid @RequestBody CertificateRequest req,
                                                      Principal principal) {
        return ResponseEntity.ok(certService.issueCertificate(req, principal.getName()));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<CertificateResponse>> getAll() {
        return ResponseEntity.ok(certService.getAllCertificates());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CertificateResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(certService.getCertificateById(id));
    }

    @PostMapping("/{id}/revoke")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> revoke(@PathVariable Long id,
                                        @RequestBody Map<String, String> body,
                                        Principal principal) {
        String reason = body.getOrDefault("reason", "unspecified");
        certService.revokeCertificate(id, reason, principal.getName());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/download")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        byte[] pem = certService.downloadCertificatePem(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"certificate.pem\"")
                .contentType(MediaType.TEXT_PLAIN)
                .body(pem);
    }
}
