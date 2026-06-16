package com.example.vrfnode.controller;

import com.example.vrfnode.config.NodeConfig;
import com.example.vrfnode.dto.HealthResponse;
import com.example.vrfnode.service.NodeStateService;
import com.example.vrfnode.service.ThresholdBlsVrfService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final NodeStateService nodeStateService;
    private final NodeConfig nodeConfig;
    private final ThresholdBlsVrfService vrfService;

    public HealthController(NodeStateService nodeStateService, NodeConfig nodeConfig, ThresholdBlsVrfService vrfService) {
        this.nodeStateService = nodeStateService;
        this.nodeConfig = nodeConfig;
        this.vrfService = vrfService;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        boolean failed = nodeStateService.isFailed();
        return new HealthResponse(
                nodeConfig.nodeId(),
                failed ? "DOWN" : "UP",
                failed,
                nodeStateService.getDelayMs(),
                nodeStateService.isMalicious(),
                nodeStateService.getAttackType().name(),
                nodeStateService.getAttackProbability(),
                vrfService.publicKeyHex(),
                nodeConfig.schemeName()
        );
    }
}
