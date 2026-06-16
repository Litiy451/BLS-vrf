package com.example.vrfnode.service;

import com.example.vrfnode.config.NodeConfig;
import com.example.vrfnode.dto.VrfResponse;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ThresholdBlsVrfServiceTest {

    @Test
    void corruptShare_shouldKeepShareAndProofCoupled() {
        ThresholdBlsVrfService service = new ThresholdBlsVrfService(
                new NodeConfig("node-1", "BLS_VRF", "test-secret-node-1", 3, 7)
        );

        VrfResponse original = service.evaluateShare("input-1");
        VrfResponse corrupted = service.corruptShare(original);

        assertAll(
                () -> assertEquals(original.input(), corrupted.input()),
                () -> assertEquals(corrupted.share(), corrupted.proof()),
                () -> assertFalse(original.publicKey().isBlank()),
                () -> assertEquals(2, original.generationOperationCount()),
                () -> assertEquals(10, original.generationComplexityMs()),
                () -> assertNotEquals(original.share(), corrupted.share()),
                () -> assertEquals(original.generationComplexityMs(), corrupted.generationComplexityMs()),
                () -> assertEquals(48, corrupted.shareSizeBytes()),
                () -> assertEquals(52, corrupted.responseSizeBytes())
        );
    }
}
