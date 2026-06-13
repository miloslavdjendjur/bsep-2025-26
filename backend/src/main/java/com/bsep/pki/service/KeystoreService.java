package com.bsep.pki.service;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;

@Service
@Slf4j
public class KeystoreService {

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    @Value("${pki.keystore.path}")
    private String keystorePath;

    @Value("${pki.keystore.password}")
    private String keystorePassword;

    private KeyStore keyStore;

    @PostConstruct
    public void init() {
        File ksFile = getKeystoreFile();
        try {
            keyStore = KeyStore.getInstance("JKS");
            if (ksFile.exists()) {
                try (FileInputStream fis = new FileInputStream(ksFile)) {
                    keyStore.load(fis, keystorePassword.toCharArray());
                }
                log.info("Loaded existing keystore from {}", ksFile.getAbsolutePath());
            } else {
                ksFile.getParentFile().mkdirs();
                keyStore.load(null, keystorePassword.toCharArray());
                save();
                log.info("Created new keystore at {}", ksFile.getAbsolutePath());
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize keystore", e);
        }
    }

    public void saveKeyPairEntry(String alias, PrivateKey privateKey,
                                  X509Certificate[] chain) {
        try {
            keyStore.setKeyEntry(alias, privateKey, keystorePassword.toCharArray(), chain);
            save();
            log.info("Saved key pair entry with alias '{}'", alias);
        } catch (Exception e) {
            throw new RuntimeException("Failed to save key pair entry: " + alias, e);
        }
    }

    public void saveTrustedCertEntry(String alias, X509Certificate cert) {
        try {
            keyStore.setCertificateEntry(alias, cert);
            save();
            log.info("Saved trusted cert entry with alias '{}'", alias);
        } catch (Exception e) {
            throw new RuntimeException("Failed to save trusted cert entry: " + alias, e);
        }
    }

    public X509Certificate getCertificate(String alias) {
        try {
            return (X509Certificate) keyStore.getCertificate(alias);
        } catch (Exception e) {
            throw new RuntimeException("Failed to get certificate for alias: " + alias, e);
        }
    }

    public PrivateKey getPrivateKey(String alias) {
        try {
            return (PrivateKey) keyStore.getKey(alias, keystorePassword.toCharArray());
        } catch (Exception e) {
            throw new RuntimeException("Failed to get private key for alias: " + alias, e);
        }
    }

    public X509Certificate[] getCertificateChain(String alias) {
        try {
            java.security.cert.Certificate[] chain = keyStore.getCertificateChain(alias);
            if (chain == null) return null;
            X509Certificate[] x509 = new X509Certificate[chain.length];
            for (int i = 0; i < chain.length; i++) {
                x509[i] = (X509Certificate) chain[i];
            }
            return x509;
        } catch (Exception e) {
            throw new RuntimeException("Failed to get certificate chain for alias: " + alias, e);
        }
    }

    private void save() throws Exception {
        File ksFile = getKeystoreFile();
        try (FileOutputStream fos = new FileOutputStream(ksFile)) {
            keyStore.store(fos, keystorePassword.toCharArray());
        }
    }

    private File getKeystoreFile() {
        String path = keystorePath;
        if (!new File(path).isAbsolute()) {
            path = System.getProperty("user.dir") + File.separator + path;
        }
        return new File(path);
    }
}
