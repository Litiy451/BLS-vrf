package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

@Service
public class RoundRobinNodeSelector {

    private final VrfNodesConfig config;
    private final AtomicInteger index = new AtomicInteger(0);

    public RoundRobinNodeSelector(VrfNodesConfig config) {
        this.config = config;
    }

    public String nextNodeUrl() {
        List<String> nodes = config.nodeUrls();
        if (nodes.isEmpty()) {
            throw new IllegalStateException("No VRF nodes configured");
        }

        int current = Math.floorMod(index.getAndIncrement(), nodes.size());
        return nodes.get(current);
    }
}
