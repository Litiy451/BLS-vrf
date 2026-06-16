package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.NodeVrfResponse;
import com.example.coordinator.dto.VrfRequest;
import com.example.coordinator.dto.VrfResponse;
import com.example.coordinator.exception.CoordinatorException;
import com.example.coordinator.model.CoordinatorMode;
import com.example.coordinator.model.ErrorType;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.NamedParameterSpec;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CoordinatorServiceTest {

    private static final String SCHEME = "BLS_VRF";
    private static final String INPUT = "input-1";
    private static final String NODE_1 = "http://node-1";
    private static final String NODE_2 = "http://node-2";
    private static final String NODE_3 = "http://node-3";
    private static final String NODE_4 = "http://node-4";

    @Test
    void process_shouldNotContactFourthNode_whenNormalCommitteeMissesThreshold() {
        NodeClientService nodeClientService = nodeClientWithNode2Unavailable();
        CoordinatorService service = coordinatorService(nodeClientService);

        VrfResponse response = service.process(new VrfRequest(INPUT, CoordinatorMode.NORMAL));

        assertAll(
                () -> assertFalse(response.success()),
                () -> assertEquals(ErrorType.THRESHOLD_NOT_REACHED.name(), response.errorType()),
                () -> assertEquals(3, response.nodesContacted()),
                () -> assertEquals(0, response.retryCount())
        );
        verify(nodeClientService, never()).evaluate(NODE_4, INPUT);
    }

    @Test
    void process_shouldContactFourthNode_whenRetryCommitteeMissesThreshold() {
        NodeClientService nodeClientService = nodeClientWithNode2Unavailable();
        CoordinatorService service = coordinatorService(nodeClientService);

        VrfResponse response = service.process(new VrfRequest(INPUT, CoordinatorMode.RETRY));

        assertAll(
                () -> assertTrue(response.success()),
                () -> assertEquals(4, response.nodesContacted()),
                () -> assertEquals(1, response.retryCount()),
                () -> assertEquals(3, response.sharesCollected())
        );
        verify(nodeClientService).evaluate(NODE_4, INPUT);
    }

    private NodeClientService nodeClientWithNode2Unavailable() {
        NodeClientService nodeClientService = mock(NodeClientService.class);
        when(nodeClientService.evaluate(NODE_1, INPUT)).thenReturn(share("node-1", INPUT));
        when(nodeClientService.evaluate(NODE_2, INPUT)).thenThrow(new CoordinatorException(
                ErrorType.NODE_UNAVAILABLE,
                "node-2 is withholding"
        ));
        when(nodeClientService.evaluate(NODE_3, INPUT)).thenReturn(share("node-3", INPUT));
        when(nodeClientService.evaluate(NODE_4, INPUT)).thenReturn(share("node-4", INPUT));
        return nodeClientService;
    }

    private CoordinatorService coordinatorService(NodeClientService nodeClientService) {
        VrfNodesConfig config = new VrfNodesConfig(
                String.join(",", NODE_1, NODE_2, NODE_3, NODE_4),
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
        );
        CoordinatorSettingsService settingsService = new CoordinatorSettingsService(config);
        return new CoordinatorService(
                nodeClientService,
                new ProofVerificationService(config),
                new RoundRobinNodeSelector(config),
                new MetricsService(),
                config,
                settingsService
        );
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

    private void update(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private void update(Signature signature, String value) throws Exception {
        signature.update(value.getBytes(StandardCharsets.UTF_8));
        signature.update((byte) 0);
    }
}
