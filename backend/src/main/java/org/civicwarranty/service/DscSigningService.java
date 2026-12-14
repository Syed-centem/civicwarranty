package org.civicwarranty.service;

import org.civicwarranty.config.AppProperties;
import org.civicwarranty.domain.DscSignature;
import org.civicwarranty.domain.WorkspaceScope;
import org.civicwarranty.repository.DscSignatureRepository;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.X509Certificate;
import java.util.Base64;

@Service
public class DscSigningService {

    private final AppProperties props;
    private final DscSignatureRepository dscSignatureRepository;

    public DscSigningService(AppProperties props, DscSignatureRepository dscSignatureRepository) {
        this.props = props;
        this.dscSignatureRepository = dscSignatureRepository;
    }

    public DscSignature signAndStore(WorkspaceScope scope,
                                     String sandboxSessionId,
                                     String documentType,
                                     Long documentId,
                                     String canonicalPayload,
                                     Long signerUserId) {
        try {
            KeyMaterial km = loadKeyMaterial();
            byte[] payloadBytes = canonicalPayload.getBytes(StandardCharsets.UTF_8);
            String payloadSha256 = HashUtils.sha256Hex(payloadBytes);

            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(km.privateKey());
            signer.update(payloadBytes);
            byte[] sigBytes = signer.sign();
            String sigBase64 = Base64.getEncoder().encodeToString(sigBytes);

            boolean verified = verifyWithCertificate(km.certificate(), payloadBytes, sigBytes);
            if (!verified) {
                throw new IllegalStateException("Generated DSC signature failed immediate self-verification");
            }

            DscSignature record = new DscSignature();
            record.assignScope(scope, sandboxSessionId);
            record.setDocumentType(documentType);
            record.setDocumentId(documentId);
            record.setCertificateSerial(km.certificate().getSerialNumber().toString(16).toUpperCase());
            record.setSubjectDn(km.certificate().getSubjectX500Principal().getName());
            record.setPayloadSha256(payloadSha256);
            record.setSignatureBase64(sigBase64);
            record.setVerified(true);
            record.setSignedByUserId(signerUserId);
            return dscSignatureRepository.save(record);
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("PKCS#12 DSC signing failed: " + e.getMessage(), e);
        }
    }

    public boolean verifySignature(Long signatureId, String canonicalPayload) {
        DscSignature sig = dscSignatureRepository.findById(signatureId)
                .orElseThrow(() -> new IllegalArgumentException("DSC signature not found: " + signatureId));
        return verifyRecord(sig, canonicalPayload);
    }

    public boolean verifyRecord(DscSignature sig, String canonicalPayload) {
        try {
            byte[] payloadBytes = canonicalPayload.getBytes(StandardCharsets.UTF_8);
            String payloadHash = HashUtils.sha256Hex(payloadBytes);
            if (!payloadHash.equalsIgnoreCase(sig.getPayloadSha256())) {
                return false;
            }
            KeyMaterial km = loadKeyMaterial();
            byte[] sigBytes = Base64.getDecoder().decode(sig.getSignatureBase64());
            return verifyWithCertificate(km.certificate(), payloadBytes, sigBytes);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean verifyWithCertificate(X509Certificate cert, byte[] payloadBytes, byte[] sigBytes) throws Exception {
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(cert.getPublicKey());
        verifier.update(payloadBytes);
        return verifier.verify(sigBytes);
    }

    private KeyMaterial loadKeyMaterial() throws Exception {
        Path path = Path.of(props.getDsc().getKeystorePath());
        KeyStore ks = KeyStore.getInstance("PKCS12");
        char[] pwd = props.getDsc().getKeystorePassword().toCharArray();
        try (InputStream is = Files.newInputStream(path)) {
            ks.load(is, pwd);
        }
        String alias = props.getDsc().getKeyAlias();
        PrivateKey privateKey = (PrivateKey) ks.getKey(alias, pwd);
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);
        if (privateKey == null || cert == null) {
            throw new IllegalStateException("PKCS#12 keystore missing private key or X.509 cert for alias: " + alias);
        }
        return new KeyMaterial(privateKey, cert);
    }

    private record KeyMaterial(PrivateKey privateKey, X509Certificate certificate) {}
}
