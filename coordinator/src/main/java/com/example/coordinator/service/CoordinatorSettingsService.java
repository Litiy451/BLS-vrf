package com.example.coordinator.service;

import com.example.coordinator.config.VrfNodesConfig;
import com.example.coordinator.dto.CoordinatorSettingsRequest;
import com.example.coordinator.dto.CoordinatorSettingsResponse;
import com.example.coordinator.model.VerificationStrategy;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class CoordinatorSettingsService {

    private final AtomicInteger threshold;
    private final AtomicLong requestDelayMs;
    private final AtomicLong requestJitterMs;
    private final AtomicLong networkDelayMs;
    private final AtomicLong networkJitterMs;
    private final AtomicLong perNodeOverheadMs;
    private final AtomicLong hashToCurveCostMs;
    private final AtomicLong scalarMultiplicationCostMs;
    private final AtomicLong pairingCostMs;
    private final AtomicLong g1AddCostMs;
    private final AtomicLong interpolationCostMs;
    private final AtomicReference<VerificationStrategy> verificationStrategy;
    private final AtomicReference<Double> retryFailureProbability;

    public CoordinatorSettingsService(VrfNodesConfig config) {
        this.threshold = new AtomicInteger(config.threshold());
        this.requestDelayMs = new AtomicLong(config.requestDelayMs());
        this.requestJitterMs = new AtomicLong(config.requestJitterMs());
        this.networkDelayMs = new AtomicLong(config.networkDelayMs());
        this.networkJitterMs = new AtomicLong(config.networkJitterMs());
        this.perNodeOverheadMs = new AtomicLong(config.perNodeOverheadMs());
        this.hashToCurveCostMs = new AtomicLong(config.hashToCurveCostMs());
        this.scalarMultiplicationCostMs = new AtomicLong(config.scalarMultiplicationCostMs());
        this.pairingCostMs = new AtomicLong(config.pairingCostMs());
        this.g1AddCostMs = new AtomicLong(config.g1AddCostMs());
        this.interpolationCostMs = new AtomicLong(config.interpolationCostMs());
        this.verificationStrategy = new AtomicReference<>(parseStrategy(config.verificationStrategy()));
        this.retryFailureProbability = new AtomicReference<>(config.retryFailureProbability());
    }

    public CoordinatorSettingsResponse current() {
        return new CoordinatorSettingsResponse(
                threshold.get(),
                requestDelayMs.get(),
                requestJitterMs.get(),
                networkDelayMs.get(),
                networkJitterMs.get(),
                perNodeOverheadMs.get(),
                hashToCurveCostMs.get(),
                scalarMultiplicationCostMs.get(),
                pairingCostMs.get(),
                g1AddCostMs.get(),
                interpolationCostMs.get(),
                verificationStrategy.get().name(),
                retryFailureProbability.get()
        );
    }

    public CoordinatorSettingsResponse update(CoordinatorSettingsRequest request) {
        threshold.set(request.threshold());
        requestDelayMs.set(request.requestDelayMs());
        requestJitterMs.set(request.requestJitterMs());
        networkDelayMs.set(request.networkDelayMs());
        networkJitterMs.set(request.networkJitterMs());
        perNodeOverheadMs.set(request.perNodeOverheadMs());
        hashToCurveCostMs.set(request.hashToCurveCostMs());
        scalarMultiplicationCostMs.set(request.scalarMultiplicationCostMs());
        pairingCostMs.set(request.pairingCostMs());
        g1AddCostMs.set(request.g1AddCostMs());
        interpolationCostMs.set(request.interpolationCostMs());
        verificationStrategy.set(parseStrategy(request.verificationStrategy()));
        retryFailureProbability.set(request.retryFailureProbability());
        return current();
    }

    public int threshold() {
        return threshold.get();
    }

    public long requestDelayMs() {
        return requestDelayMs.get();
    }

    public long requestJitterMs() {
        return requestJitterMs.get();
    }

    public long networkDelayMs() {
        return networkDelayMs.get();
    }

    public long networkJitterMs() {
        return networkJitterMs.get();
    }

    public long perNodeOverheadMs() {
        return perNodeOverheadMs.get();
    }

    public long hashToCurveCostMs() {
        return hashToCurveCostMs.get();
    }

    public long scalarMultiplicationCostMs() {
        return scalarMultiplicationCostMs.get();
    }

    public long pairingCostMs() {
        return pairingCostMs.get();
    }

    public long g1AddCostMs() {
        return g1AddCostMs.get();
    }

    public long interpolationCostMs() {
        return interpolationCostMs.get();
    }

    public VerificationStrategy verificationStrategy() {
        return verificationStrategy.get();
    }

    public double retryFailureProbability() {
        return retryFailureProbability.get();
    }

    private VerificationStrategy parseStrategy(String value) {
        if (value == null || value.isBlank()) {
            return VerificationStrategy.COMPARE;
        }
        return VerificationStrategy.valueOf(value.trim().toUpperCase());
    }
}
