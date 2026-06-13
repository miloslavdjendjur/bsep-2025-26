package com.bsep.pki.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PasswordEntryRequest {
    @NotBlank
    private String siteName;

    @NotBlank
    private String username;

    @NotBlank
    private String encryptedPassword;
}
