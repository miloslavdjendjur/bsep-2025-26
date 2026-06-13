package com.bsep.pki.service;

import com.bsep.pki.dto.CertificateRequest;
import com.bsep.pki.dto.CertificateResponse;
import com.bsep.pki.model.Certificate;
import com.bsep.pki.model.User;
import com.bsep.pki.repository.CertificateRepository;
import com.bsep.pki.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.*;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.bouncycastle.cert.jcajce.JcaX509ExtensionUtils;

import java.io.StringWriter;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.time.ZoneId;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class CertificateService {

    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");

    private final CertificateRepository certRepository;
    private final UserRepository userRepository;
    private final KeystoreService keystoreService;

    @Transactional
    public CertificateResponse issueCertificate(CertificateRequest req, String issuerEmail) {
        User issuerUser = userRepository.findByEmail(issuerEmail)
                .orElseThrow(() -> new RuntimeException("User not found: " + issuerEmail));

        Certificate.CertificateType type = Certificate.CertificateType.valueOf(req.getType().toUpperCase());

        // Validate issuer cert for INTERMEDIATE and END_ENTITY
        Certificate issuerCert = null;
        X509Certificate issuerX509 = null;
        PrivateKey issuerPrivKey = null;

        if (type != Certificate.CertificateType.ROOT) {
            if (req.getIssuerId() == null) {
                throw new IllegalArgumentException("Issuer ID is required for non-root certificates");
            }
            issuerCert = certRepository.findById(req.getIssuerId())
                    .orElseThrow(() -> new RuntimeException("Issuer certificate not found"));

            if (issuerCert.isRevoked()) {
                throw new IllegalStateException("Issuer certificate is revoked");
            }
            if (req.getValidTo().isAfter(issuerCert.getValidTo())) {
                throw new IllegalArgumentException("Certificate validity cannot exceed issuer validity");
            }
            if (!issuerCert.isCaCertificate()) {
                throw new IllegalArgumentException("Issuer is not a CA certificate");
            }

            // Enforce max chain depth: ROOT(0) → INTERMEDIATE(1) → END_ENTITY(2)
            int issuerDepth = getChainDepth(issuerCert);
            if (type == Certificate.CertificateType.INTERMEDIATE && issuerDepth >= 1) {
                throw new IllegalArgumentException("Chain depth exceeded: only one level of Intermediate CA is allowed");
            }
            if (type == Certificate.CertificateType.END_ENTITY && issuerDepth > 1) {
                throw new IllegalArgumentException("Chain depth exceeded: End-Entity must be signed by Root or Intermediate");
            }

            issuerX509 = keystoreService.getCertificate(issuerCert.getKeystoreAlias());
            issuerPrivKey = keystoreService.getPrivateKey(issuerCert.getKeystoreAlias());

            if (issuerPrivKey == null) {
                throw new IllegalStateException("Private key not available for issuer certificate");
            }
        }

        try {
            // Generate new key pair
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA", "BC");
            kpg.initialize(2048);
            KeyPair keyPair = kpg.generateKeyPair();

            String serialNumber = new BigInteger(160, new SecureRandom()).toString(16).toUpperCase();
            String alias = "cert-" + serialNumber.toLowerCase();

            X500Name subject = buildX500Name(req);
            X500Name issuerName = (type == Certificate.CertificateType.ROOT)
                    ? subject
                    : new X500Name(issuerX509.getSubjectX500Principal().getName());

            Date notBefore = Date.from(req.getValidFrom().atZone(ZoneId.systemDefault()).toInstant());
            Date notAfter = Date.from(req.getValidTo().atZone(ZoneId.systemDefault()).toInstant());

            X509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
                    issuerName,
                    new BigInteger(serialNumber, 16),
                    notBefore,
                    notAfter,
                    subject,
                    keyPair.getPublic()
            );

            // Add extensions
            addExtensions(certBuilder, req, type, keyPair.getPublic(),
                    (issuerX509 != null) ? issuerX509.getPublicKey() : keyPair.getPublic());

            PrivateKey signingKey = (type == Certificate.CertificateType.ROOT)
                    ? keyPair.getPrivate()
                    : issuerPrivKey;

            ContentSigner signer = new JcaContentSignerBuilder("SHA256WithRSA")
                    .setProvider("BC")
                    .build(signingKey);

            X509CertificateHolder holder = certBuilder.build(signer);
            X509Certificate x509 = new JcaX509CertificateConverter()
                    .setProvider("BC")
                    .getCertificate(holder);

            // Build chain for keystore
            X509Certificate[] chain;
            if (type == Certificate.CertificateType.ROOT) {
                chain = new X509Certificate[]{x509};
            } else {
                X509Certificate[] issuerChain = keystoreService.getCertificateChain(issuerCert.getKeystoreAlias());
                chain = new X509Certificate[issuerChain.length + 1];
                chain[0] = x509;
                System.arraycopy(issuerChain, 0, chain, 1, issuerChain.length);
            }

            if (type == Certificate.CertificateType.END_ENTITY) {
                keystoreService.saveTrustedCertEntry(alias, x509);
            } else {
                keystoreService.saveKeyPairEntry(alias, keyPair.getPrivate(), chain);
            }

            // Persist metadata
            Certificate cert = new Certificate();
            cert.setSerialNumber(serialNumber);
            cert.setType(type);
            cert.setCommonName(req.getCommonName());
            cert.setOrganization(req.getOrganization());
            cert.setOrganizationalUnit(req.getOrganizationalUnit());
            cert.setCountry(req.getCountry());
            cert.setState(req.getState());
            cert.setLocality(req.getLocality());
            cert.setEmail(req.getEmail());
            cert.setValidFrom(req.getValidFrom());
            cert.setValidTo(req.getValidTo());
            cert.setIssuer(issuerCert);
            cert.setKeystoreAlias(alias);
            cert.setCaCertificate(type != Certificate.CertificateType.END_ENTITY);
            cert.setKeyUsage(req.getKeyUsage() != null ? String.join(",", req.getKeyUsage()) : null);
            cert.setExtendedKeyUsage(req.getExtendedKeyUsage() != null ? String.join(",", req.getExtendedKeyUsage()) : null);

            if (type == Certificate.CertificateType.END_ENTITY && req.getOwnerId() != null) {
                userRepository.findById(req.getOwnerId()).ifPresent(cert::setOwner);
            }

            certRepository.save(cert);

            AUDIT.info("Certificate issued: type={}, serial={}, CN={}, by={}",
                    type, serialNumber, req.getCommonName(), issuerEmail);

            return toResponse(cert);

        } catch (Exception e) {
            log.error("Failed to issue certificate", e);
            throw new RuntimeException("Certificate issuance failed: " + e.getMessage(), e);
        }
    }

    @Transactional
    public void revokeCertificate(Long certId, String reason, String requestingUserEmail) {
        Certificate cert = certRepository.findById(certId)
                .orElseThrow(() -> new RuntimeException("Certificate not found"));

        if (cert.isRevoked()) {
            throw new IllegalStateException("Certificate is already revoked");
        }

        cert.setRevoked(true);
        cert.setRevocationReason(reason);
        cert.setRevokedAt(java.time.LocalDateTime.now());
        certRepository.save(cert);

        AUDIT.info("Certificate revoked: serial={}, reason={}, by={}", cert.getSerialNumber(), reason, requestingUserEmail);
    }

    public List<CertificateResponse> getAllCertificates() {
        return certRepository.findAll().stream().map(this::toResponse).toList();
    }

    public CertificateResponse getCertificateById(Long id) {
        Certificate cert = certRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Certificate not found"));
        return toResponse(cert);
    }

    public byte[] downloadCertificatePem(Long id) {
        Certificate cert = certRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Certificate not found"));
        X509Certificate x509 = keystoreService.getCertificate(cert.getKeystoreAlias());
        try {
            StringWriter sw = new StringWriter();
            try (org.bouncycastle.openssl.jcajce.JcaPEMWriter pw = new org.bouncycastle.openssl.jcajce.JcaPEMWriter(sw)) {
                pw.writeObject(x509);
            }
            return sw.toString().getBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to encode certificate as PEM", e);
        }
    }

    private void addExtensions(X509v3CertificateBuilder builder, CertificateRequest req,
                                Certificate.CertificateType type, PublicKey subjectKey, PublicKey issuerKey) throws Exception {
        builder.addExtension(Extension.subjectKeyIdentifier, false,
                new JcaX509ExtensionUtils().createSubjectKeyIdentifier(subjectKey));

        builder.addExtension(Extension.authorityKeyIdentifier, false,
                new JcaX509ExtensionUtils().createAuthorityKeyIdentifier(issuerKey));

        boolean isCA = (type != Certificate.CertificateType.END_ENTITY);
        builder.addExtension(Extension.basicConstraints, true,
                new BasicConstraints(isCA));

        if (req.getKeyUsage() != null && !req.getKeyUsage().isEmpty()) {
            int kuBits = buildKeyUsageBits(req.getKeyUsage());
            builder.addExtension(Extension.keyUsage, true, new KeyUsage(kuBits));
        }
    }

    private int buildKeyUsageBits(List<String> usages) {
        int bits = 0;
        for (String u : usages) {
            switch (u.trim()) {
                case "digitalSignature" -> bits |= KeyUsage.digitalSignature;
                case "nonRepudiation"   -> bits |= KeyUsage.nonRepudiation;
                case "keyEncipherment"  -> bits |= KeyUsage.keyEncipherment;
                case "dataEncipherment" -> bits |= KeyUsage.dataEncipherment;
                case "keyAgreement"     -> bits |= KeyUsage.keyAgreement;
                case "keyCertSign"      -> bits |= KeyUsage.keyCertSign;
                case "cRLSign"          -> bits |= KeyUsage.cRLSign;
            }
        }
        return bits;
    }

    private X500Name buildX500Name(CertificateRequest req) {
        StringBuilder sb = new StringBuilder();
        appendRDN(sb, "CN", req.getCommonName());
        appendRDN(sb, "O", req.getOrganization());
        appendRDN(sb, "OU", req.getOrganizationalUnit());
        appendRDN(sb, "C", req.getCountry());
        appendRDN(sb, "ST", req.getState());
        appendRDN(sb, "L", req.getLocality());
        appendRDN(sb, "EMAILADDRESS", req.getEmail());
        return new X500Name(sb.toString());
    }

    private void appendRDN(StringBuilder sb, String key, String value) {
        if (value != null && !value.isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(key).append("=").append(value);
        }
    }

    /** Returns 0 for ROOT, 1 for INTERMEDIATE, 2 for END_ENTITY etc. */
    private int getChainDepth(Certificate cert) {
        int depth = 0;
        Certificate current = cert;
        while (current.getIssuer() != null) {
            depth++;
            current = current.getIssuer();
        }
        return depth;
    }

    public CertificateResponse toResponse(Certificate cert) {
        CertificateResponse r = new CertificateResponse();
        r.setId(cert.getId());
        r.setSerialNumber(cert.getSerialNumber());
        r.setType(cert.getType().name());
        r.setCommonName(cert.getCommonName());
        r.setOrganization(cert.getOrganization());
        r.setOrganizationalUnit(cert.getOrganizationalUnit());
        r.setCountry(cert.getCountry());
        r.setEmail(cert.getEmail());
        r.setValidFrom(cert.getValidFrom());
        r.setValidTo(cert.getValidTo());
        r.setRevoked(cert.isRevoked());
        r.setRevocationReason(cert.getRevocationReason());
        r.setRevokedAt(cert.getRevokedAt());
        r.setKeyUsage(cert.getKeyUsage());
        r.setExtendedKeyUsage(cert.getExtendedKeyUsage());
        r.setCaCertificate(cert.isCaCertificate());
        r.setCreatedAt(cert.getCreatedAt());
        if (cert.getIssuer() != null) {
            r.setIssuerId(cert.getIssuer().getId());
            r.setIssuerCommonName(cert.getIssuer().getCommonName());
        }
        return r;
    }
}
