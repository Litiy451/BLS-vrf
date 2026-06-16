package com.example.vrfnode.controller;

import com.example.vrfnode.dto.VrfRequest;
import com.example.vrfnode.dto.VrfResponse;
import com.example.vrfnode.exception.NodeUnavailableException;
import com.example.vrfnode.model.AttackType;
import com.example.vrfnode.service.NodeStateService;
import com.example.vrfnode.service.ThresholdBlsVrfService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/vrf")
public class VrfController {

    private final ThresholdBlsVrfService thresholdBlsVrfService;
    private final NodeStateService nodeStateService;

    public VrfController(ThresholdBlsVrfService thresholdBlsVrfService, NodeStateService nodeStateService) {
        this.thresholdBlsVrfService = thresholdBlsVrfService;
        this.nodeStateService = nodeStateService;
    }

    @PostMapping("/evaluate")
    public VrfResponse evaluate(@Valid @RequestBody VrfRequest request) {
        nodeStateService.ensureAvailable();

        nodeStateService.applyDelayIfNeeded();

        VrfResponse response = thresholdBlsVrfService.evaluateShare(request.input());
        if (nodeStateService.shouldAttack()) {
            if (nodeStateService.getAttackType() == AttackType.WITHHOLD_SHARE_ATTACK) {
                throw new NodeUnavailableException("Malicious node withheld its BLS VRF share");
            }
            response = thresholdBlsVrfService.corruptShare(response);
        }

        return response;
    }
}
