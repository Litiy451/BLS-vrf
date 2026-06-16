package com.example.vrfnode.service;

import com.example.vrfnode.config.NodeConfig;
import com.example.vrfnode.dto.VrfResponse;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.NamedParameterSpec;
import java.util.HexFormat;

@Service
public class ThresholdBlsVrfService {

    public static final int SHARE_SIZE_BYTES = 48;
    public static final int NODE_ID_SIZE_BYTES = 4;
    public static final long GENERATION_OPERATION_COUNT = 2;

    private final NodeConfig nodeConfig;
    private final KeyPair keyPair;
    private final String publicKeyHex;

    public ThresholdBlsVrfService(NodeConfig nodeConfig) {
        this.nodeConfig = nodeConfig;
        this.keyPair = keyPairFromSeed(effectiveSecretSeed());
        this.publicKeyHex = HexFormat.of().formatHex(keyPair.getPublic().getEncoded());
    }

    public VrfResponse evaluateShare(String input) {
        long started = System.nanoTime();
        long generationComplexityMs = generationComplexityMs();
        applyModeledCost(generationComplexityMs);

        String proof = signHex(input);
        String share = shareFor(nodeConfig.nodeId(), input, proof);
        long generationTimeMs = (System.nanoTime() - started) / 1_000_000;

        return new VrfResponse(
                input,
                share,
                proof,
                nodeConfig.nodeId(),
                publicKeyHex,
                nodeConfig.schemeName(),
                SHARE_SIZE_BYTES,
                responseSizeBytes(),
                GENERATION_OPERATION_COUNT,
                generationComplexityMs,
                generationTimeMs
        );
    }

    public VrfResponse corruptShare(VrfResponse response) {
        String corruptedShare = corruptHex(response.share());
        return new VrfResponse(
                response.input(),
                corruptedShare,
                corruptedShare,
                response.nodeId(),
                response.publicKey(),
                response.scheme(),
                response.shareSizeBytes(),
                response.responseSizeBytes(),
                response.generationOperationCount(),
                response.generationComplexityMs(),
                response.generationTimeMs()
        );
    }

    public String publicKeyHex() {
        return publicKeyHex;
    }

    private int responseSizeBytes() {
        return SHARE_SIZE_BYTES + NODE_ID_SIZE_BYTES;
    }

    private String shareFor(String nodeId, String input, String proof) {
        return hashHex("threshold-bls-vrf-share", SHARE_SIZE_BYTES, nodeConfig.schemeName(), nodeId, input, proof);
    }

    private String corruptHex(String value) {
        if (value == null || value.isBlank()) {
            return "00";
        }
        char replacement = value.charAt(0) == '0' ? '1' : '0';
        return replacement + value.substring(1);
    }

    private String signHex(String input) {
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(keyPair.getPrivate());
            update(signature, "threshold-bls-vrf-share-signature");
            update(signature, nodeConfig.schemeName());
            update(signature, nodeConfig.nodeId());
            update(signature, input);
            return HexFormat.of().formatHex(signature.sign());
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute modeled BLS VRF signature share", e);
        }
    }

    private KeyPair keyPairFromSeed(String seed) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("Ed25519");
            SecureRandom random = SecureRandom.getInstance("SHA1PRNG");
            random.setSeed(seed.getBytes(StandardCharsets.UTF_8));
            generator.initialize(NamedParameterSpec.ED25519, random);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize modeled BLS key share", e);
        }
    }

    private String effectiveSecretSeed() {
        if (nodeConfig.secretSeed() == null || nodeConfig.secretSeed().isBlank()) {
            return "demo-secret-share-" + nodeConfig.nodeId();
        }
        return nodeConfig.secretSeed();
    }

    private long generationComplexityMs() {
        return Math.max(0, nodeConfig.hashToCurveCostMs())
                + Math.max(0, nodeConfig.scalarMultiplicationCostMs());
    }

    private String hashHex(String domain, int bytes, String... values) {
        try {
            byte[] expanded = new byte[bytes];
            int offset = 0;
            int counter = 0;
            while (offset < bytes) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                digest.update((byte) counter++);
                update(digest, domain);
                for (String value : values) {
                    update(digest, value);
                }
                byte[] block = digest.digest();
                int length = Math.min(block.length, bytes - offset);
                System.arraycopy(block, 0, expanded, offset, length);
                offset += length;
            }
            return HexFormat.of().formatHex(expanded);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute modeled BLS VRF share", e);
        }
    }

    private void update(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private void update(Signature signature, String value) throws Exception {
        signature.update(value.getBytes(StandardCharsets.UTF_8));
        signature.update((byte) 0);
    }

    private void applyModeledCost(long delayMs) {
        if (delayMs <= 0) {
            return;
        }
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while applying modeled share generation cost", e);
        }
    }
}
