package com.example.coordinator.controller;

import com.example.coordinator.dto.DelayRequest;
import com.example.coordinator.dto.MaliciousConfigRequest;
import com.example.coordinator.dto.NodeStatusResponse;
import com.example.coordinator.service.NodeManagementService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/nodes")
public class NodeManagementController {

    private final NodeManagementService nodeManagementService;

    public NodeManagementController(NodeManagementService nodeManagementService) {
        this.nodeManagementService = nodeManagementService;
    }

    @GetMapping
    public List<NodeStatusResponse> listNodes() {
        return nodeManagementService.listNodes();
    }

    @PostMapping("/{nodeId}/fail")
    public NodeStatusResponse fail(@PathVariable String nodeId) {
        return nodeManagementService.fail(nodeId);
    }

    @PostMapping("/{nodeId}/recover")
    public NodeStatusResponse recover(@PathVariable String nodeId) {
        return nodeManagementService.recover(nodeId);
    }

    @PostMapping("/{nodeId}/delay")
    public NodeStatusResponse setDelay(@PathVariable String nodeId, @Valid @RequestBody DelayRequest request) {
        return nodeManagementService.setDelay(nodeId, request.delayMs());
    }

    @PostMapping("/{nodeId}/delay/clear")
    public NodeStatusResponse clearDelay(@PathVariable String nodeId) {
        return nodeManagementService.clearDelay(nodeId);
    }

    @PostMapping("/{nodeId}/malicious/enable")
    public NodeStatusResponse enableMalicious(@PathVariable String nodeId) {
        return nodeManagementService.enableMalicious(nodeId);
    }

    @PostMapping("/{nodeId}/malicious/disable")
    public NodeStatusResponse disableMalicious(@PathVariable String nodeId) {
        return nodeManagementService.disableMalicious(nodeId);
    }

    @PostMapping("/{nodeId}/malicious/config")
    public NodeStatusResponse configureMalicious(
            @PathVariable String nodeId,
            @Valid @RequestBody MaliciousConfigRequest request
    ) {
        return nodeManagementService.configureMalicious(nodeId, request.attackType(), request.probability());
    }
}
