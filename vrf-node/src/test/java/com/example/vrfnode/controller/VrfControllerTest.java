package com.example.vrfnode.controller;

import com.example.vrfnode.config.NodeConfig;
import com.example.vrfnode.dto.VrfRequest;
import com.example.vrfnode.exception.NodeUnavailableException;
import com.example.vrfnode.model.AttackType;
import com.example.vrfnode.service.NodeStateService;
import com.example.vrfnode.service.ThresholdBlsVrfService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class VrfControllerTest {

    @Test
    void evaluate_shouldWithholdShare_whenWithholdAttackIsTriggered() {
        NodeStateService nodeStateService = new NodeStateService();
        nodeStateService.configureMalicious(AttackType.WITHHOLD_SHARE_ATTACK, 1.0);
        VrfController controller = new VrfController(
                new ThresholdBlsVrfService(new NodeConfig("node-1", "BLS_VRF", "test-secret-node-1", 3, 7)),
                nodeStateService
        );

        assertThrows(
                NodeUnavailableException.class,
                () -> controller.evaluate(new VrfRequest("input-1"))
        );
    }
}
