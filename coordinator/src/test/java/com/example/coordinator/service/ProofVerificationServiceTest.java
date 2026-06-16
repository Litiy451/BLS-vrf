package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.NodeVrfResponse;
import com.example.coordinator.model.VerificationStrategy;
import com.example.coordinator.service.ProofVerificationService.AssemblyResult;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.NamedParameterSpec;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProofVerificationServiceTest {

    private static final String SCHEME = "BLS_VRF";

    private final ProofVerificationService service = new ProofVerificationService(new VrfNodesConfig(
            "http://node-1,http://node-2,http://node-3",
            SCHEME,
            3,
            1000,
            0,
            0,
            0,
            0,
            0,
            3,
            7,
            12,
            1,
            1,
            "COMPARE",
            0.0
    ));

    @Test
    void assemble_shouldCreateAggregateProof_whenThresholdSharesAreValid() {
        List<NodeVrfResponse> shares = List.of(
                share("node-1", "input-1"),
                share("node-2", "input-1"),
                share("node-3", "input-1")
        );

        AssemblyResult result = service.assemble("input-1", shares, 3, VerificationStrategy.COMPARE);

        assertAll(
                () -> assertTrue(result.success()),
                () -> assertNotNull(result.aggregateProof()),
                () -> assertNotNull(result.vrfValue()),
                () -> assertTrue(service.isAggregateValid("input-1", result)),
                () -> assertTrue(result.shareVerificationCount() > 0),
                () -> assertTrue(result.aggregateVerificationCount() > 0)
        );
    }

    @Test
    void assemble_shouldFail_whenOneShareIsCorrupted() {
        NodeVrfResponse corrupted = share("node-2", "input-1");
        String corruptedShare = corrupt(corrupted.share());
        corrupted = new NodeVrfResponse(
                corrupted.input(),
                corruptedShare,
                corrupted.proof(),
                corrupted.nodeId(),
                corrupted.publicKey(),
                corrupted.scheme(),
                corrupted.shareSizeBytes(),
                corrupted.responseSizeBytes(),
                corrupted.generationOperationCount(),
                corrupted.generationComplexityMs(),
                corrupted.generationTimeMs()
        );

        AssemblyResult result = service.assemble("input-1", List.of(
                share("node-1", "input-1"),
                corrupted,
                share("node-3", "input-1")
        ), 3, VerificationStrategy.COMPARE);

        assertFalse(result.success());
    }

    private NodeVrfResponse share(String nodeId, String input) {
        KeyPair keyPair = keyPairFromSeed("test-secret-" + nodeId);
        String publicKey = HexFormat.of().formatHex(keyPair.getPublic().getEncoded());
        String proof = signHex(keyPair, nodeId, input);
        String share = hashHex("threshold-bls-vrf-share", 48, SCHEME, nodeId, input, proof);
        return new NodeVrfResponse(input, share, proof, nodeId, publicKey, SCHEME, 48, 52, 2, 10, 0);
    }

    private String signHex(KeyPair keyPair, String nodeId, String input) {
        try {
            Signature signature = Signature.getInstance("Ed25519");
            signature.initSign(keyPair.getPrivate());
            update(signature, "threshold-bls-vrf-share-signature");
            update(signature, SCHEME);
            update(signature, nodeId);
            update(signature, input);
            return HexFormat.of().formatHex(signature.sign());
        } catch (Exception e) {
            throw new IllegalStateException(e);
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
            throw new IllegalStateException(e);
        }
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
            throw new IllegalStateException(e);
        }
    }

    private String corrupt(String value) {
        char replacement = value.charAt(0) == '0' ? '1' : '0';
        return replacement + value.substring(1);
    }

    private void update(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private void update(Signature signature, String value) throws Exception {
        signature.update(value.getBytes(StandardCharsets.UTF_8));
        signature.update((byte) 0);
    }
}
