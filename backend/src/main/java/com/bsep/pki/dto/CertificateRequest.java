package com.bsep.pki.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class CertificateRequest {

    @NotBlank
    private String type; // ROOT, INTERMEDIATE, END_ENTITY

    // X500Name
    @NotBlank
    private String commonName;
    private String organization;
    private String organizationalUnit;
    private String country;
    private String state;
    private String locality;
    private String email;

    @NotNull
    private LocalDateTime validFrom;

    @NotNull
    private LocalDateTime validTo;

    // For INTERMEDIATE and END_ENTITY — ID of issuer certificate
    private Long issuerId;

    // Extensions
    private List<String> keyUsage;
    private List<String> extendedKeyUsage;
    private boolean basicConstraintsCa;

    // Owner (for END_ENTITY, set from authenticated user if not admin)
    private Long ownerId;
}
