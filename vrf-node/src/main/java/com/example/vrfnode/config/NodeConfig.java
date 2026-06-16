package com.example.vrfnode.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vrf")
public record NodeConfig(
        String nodeId,
        String schemeName,
        String secretSeed,
        long hashToCurveCostMs,
        long scalarMultiplicationCostMs
) {
}
