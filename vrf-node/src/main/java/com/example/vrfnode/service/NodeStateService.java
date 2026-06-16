package com.example.vrfnode.service;

import com.example.vrfnode.exception.NodeUnavailableException;
import com.example.vrfnode.model.AttackType;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class NodeStateService {

    private final AtomicBoolean failed = new AtomicBoolean(false);
    private final AtomicBoolean malicious = new AtomicBoolean(false);
    private final AtomicLong delayMs = new AtomicLong(0);
    private final AtomicReference<AttackType> attackType = new AtomicReference<>(AttackType.INVALID_SHARE_ATTACK);
    private final AtomicReference<Double> attackProbability = new AtomicReference<>(0.0);

    public void fail() {
        failed.set(true);
    }

    public void recover() {
        failed.set(false);
    }

    public boolean isFailed() {
        return failed.get();
    }

    public void enableMalicious() {
        malicious.set(true);
    }

    public void disableMalicious() {
        malicious.set(false);
    }

    public boolean isMalicious() {
        return malicious.get();
    }

    public void configureMalicious(AttackType type, double probability) {
        if (probability < 0.0 || probability > 1.0) {
            throw new IllegalArgumentException("probability must be between 0.0 and 1.0");
        }
        attackType.set(type);
        attackProbability.set(probability);
        malicious.set(true);
    }

    public AttackType getAttackType() {
        return attackType.get();
    }

    public double getAttackProbability() {
        return attackProbability.get();
    }

    public boolean shouldAttack() {
        return isMalicious() && ThreadLocalRandom.current().nextDouble() < getAttackProbability();
    }

    public void setDelay(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("delayMs must be >= 0");
        }
        delayMs.set(value);
    }

    public long getDelayMs() {
        return delayMs.get();
    }

    public void clearDelay() {
        delayMs.set(0);
    }

    public void ensureAvailable() {
        if (isFailed()) {
            throw new NodeUnavailableException("Node is in failed state");
        }
    }

    public void applyDelayIfNeeded() {
        long currentDelay = getDelayMs();
        if (currentDelay <= 0) {
            return;
        }

        try {
            Thread.sleep(currentDelay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while applying delay", e);
        }
    }
}
