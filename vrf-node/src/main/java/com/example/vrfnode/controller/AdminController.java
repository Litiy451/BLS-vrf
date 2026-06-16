package com.example.vrfnode.controller;

import com.example.vrfnode.dto.DelayRequest;
import com.example.vrfnode.dto.MaliciousConfigRequest;
import com.example.vrfnode.service.NodeStateService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final NodeStateService nodeStateService;

    public AdminController(NodeStateService nodeStateService) {
        this.nodeStateService = nodeStateService;
    }

    @PostMapping("/fail")
    public ResponseEntity<Map<String, Object>> fail() {
        nodeStateService.fail();
        return ResponseEntity.ok(Map.of("failed", true));
    }

    @PostMapping("/recover")
    public ResponseEntity<Map<String, Object>> recover() {
        nodeStateService.recover();
        return ResponseEntity.ok(Map.of("failed", false));
    }

    @PostMapping("/delay")
    public ResponseEntity<Map<String, Object>> setDelay(@Valid @RequestBody DelayRequest request) {
        nodeStateService.setDelay(request.delayMs());
        return ResponseEntity.ok(Map.of("delayMs", nodeStateService.getDelayMs()));
    }

    @PostMapping("/delay/clear")
    public ResponseEntity<Map<String, Object>> clearDelay() {
        nodeStateService.clearDelay();
        return ResponseEntity.ok(Map.of("delayMs", nodeStateService.getDelayMs()));
    }

    @PostMapping("/malicious/enable")
    public ResponseEntity<Map<String, Object>> enableMalicious() {
        nodeStateService.enableMalicious();
        return ResponseEntity.ok(Map.of(
                "malicious", true,
                "attackType", nodeStateService.getAttackType().name(),
                "attackProbability", nodeStateService.getAttackProbability()
        ));
    }

    @PostMapping("/malicious/disable")
    public ResponseEntity<Map<String, Object>> disableMalicious() {
        nodeStateService.disableMalicious();
        return ResponseEntity.ok(Map.of("malicious", false));
    }

    @PostMapping("/malicious/config")
    public ResponseEntity<Map<String, Object>> configureMalicious(@Valid @RequestBody MaliciousConfigRequest request) {
        nodeStateService.configureMalicious(request.attackType(), request.probability());
        return ResponseEntity.ok(Map.of(
                "malicious", true,
                "attackType", nodeStateService.getAttackType().name(),
                "attackProbability", nodeStateService.getAttackProbability()
        ));
    }
}
