package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.NodeHealthResponse;
import com.example.coordinator.dto.NodeStatusResponse;
import com.example.coordinator.exception.CoordinatorException;
import com.example.coordinator.model.ErrorType;
import com.example.coordinator.model.VrfNode;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class NodeManagementService {

    private final VrfNodesConfig config;
    private final NodeClientService nodeClientService;

    public NodeManagementService(VrfNodesConfig config, NodeClientService nodeClientService) {
        this.config = config;
        this.nodeClientService = nodeClientService;
    }

    public List<NodeStatusResponse> listNodes() {
        List<NodeStatusResponse> statuses = new ArrayList<>();
        for (String url : config.nodeUrls()) {
            try {
                NodeHealthResponse health = nodeClientService.health(url);
                statuses.add(toStatus(url, health));
            } catch (CoordinatorException ex) {
                statuses.add(new NodeStatusResponse(extractNodeIdFromUrl(url), url, "DOWN", true, 0, false, "NONE", 0.0, null, config.schemeName()));
            }
        }
        return statuses;
    }

    public NodeStatusResponse fail(String nodeId) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.fail(node.url());
        return nodeStatus(node);
    }

    public NodeStatusResponse recover(String nodeId) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.recover(node.url());
        return nodeStatus(node);
    }

    public NodeStatusResponse setDelay(String nodeId, long delayMs) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.setDelay(node.url(), delayMs);
        return nodeStatus(node);
    }

    public NodeStatusResponse clearDelay(String nodeId) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.clearDelay(node.url());
        return nodeStatus(node);
    }

    public NodeStatusResponse enableMalicious(String nodeId) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.enableMalicious(node.url());
        return nodeStatus(node);
    }

    public NodeStatusResponse disableMalicious(String nodeId) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.disableMalicious(node.url());
        return nodeStatus(node);
    }

    public NodeStatusResponse configureMalicious(String nodeId, String attackType, double probability) {
        VrfNode node = resolveNode(nodeId);
        nodeClientService.configureMalicious(node.url(), attackType, probability);
        return nodeStatus(node);
    }

    private NodeStatusResponse nodeStatus(VrfNode node) {
        NodeHealthResponse health = nodeClientService.health(node.url());
        return toStatus(node.url(), health);
    }

    private NodeStatusResponse toStatus(String url, NodeHealthResponse health) {
        return new NodeStatusResponse(
                health.nodeId(),
                url,
                health.status(),
                health.failed(),
                health.delayMs(),
                health.malicious(),
                health.attackType(),
                health.attackProbability(),
                health.publicKey(),
                health.scheme()
        );
    }

    private VrfNode resolveNode(String nodeId) {
        for (String url : config.nodeUrls()) {
            try {
                NodeHealthResponse health = nodeClientService.health(url);
                if (health.nodeId().equals(nodeId)) {
                    return new VrfNode(nodeId, url);
                }
            } catch (CoordinatorException ignored) {
                if (extractNodeIdFromUrl(url).equals(nodeId)) {
                    return new VrfNode(nodeId, url);
                }
            }
        }
        throw new CoordinatorException(ErrorType.NODE_UNAVAILABLE, "Node not found: " + nodeId);
    }

    private String extractNodeIdFromUrl(String url) {
        String noProto = url.replace("http://", "").replace("https://", "");
        String hostPart = noProto.split(":")[0];
        return hostPart;
    }
}
