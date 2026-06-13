package com.bsep.pki.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CertificateResponse {
    private Long id;
    private String serialNumber;
    private String type;
    private String commonName;
    private String organization;
    private String organizationalUnit;
    private String country;
    private String email;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private boolean revoked;
    private String revocationReason;
    private LocalDateTime revokedAt;
    private String keyUsage;
    private String extendedKeyUsage;
    private boolean caCertificate;
    private Long issuerId;
    private String issuerCommonName;
    private LocalDateTime createdAt;
}
