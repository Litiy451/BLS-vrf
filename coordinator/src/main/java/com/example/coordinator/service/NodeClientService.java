package com.example.coordinator.service;

import com.example.coordinator.dto.NodeHealthResponse;
import com.example.coordinator.dto.NodeVrfRequest;
import com.example.coordinator.dto.NodeVrfResponse;
import com.example.coordinator.exception.CoordinatorException;
import com.example.coordinator.model.ErrorType;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.Exceptions;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeoutException;

@Service
public class NodeClientService {

    private final WebClient webClient;
    private final CoordinatorSettingsService settingsService;

    public NodeClientService(WebClient webClient, CoordinatorSettingsService settingsService) {
        this.webClient = webClient;
        this.settingsService = settingsService;
    }

    public NodeVrfResponse evaluate(String nodeUrl, String input) {
        try {
            applyDelay(settingsService.networkDelayMs(), settingsService.networkJitterMs());
            return webClient.post()
                    .uri(nodeUrl + "/vrf/evaluate")
                    .bodyValue(new NodeVrfRequest(input))
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.createException())
                    .bodyToMono(NodeVrfResponse.class)
                    .block();
        } catch (RuntimeException e) {
            throw mapException(e);
        }
    }

    public NodeHealthResponse health(String nodeUrl) {
        try {
            return webClient.get()
                    .uri(nodeUrl + "/health")
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.createException())
                    .bodyToMono(NodeHealthResponse.class)
                    .block();
        } catch (RuntimeException e) {
            throw mapException(e);
        }
    }

    public void fail(String nodeUrl) {
        postAdmin(nodeUrl, "/admin/fail", Map.of());
    }

    public void recover(String nodeUrl) {
        postAdmin(nodeUrl, "/admin/recover", Map.of());
    }

    public void setDelay(String nodeUrl, long delayMs) {
        postAdmin(nodeUrl, "/admin/delay", Map.of("delayMs", delayMs));
    }

    public void clearDelay(String nodeUrl) {
        postAdmin(nodeUrl, "/admin/delay/clear", Map.of());
    }

    public void enableMalicious(String nodeUrl) {
        postAdmin(nodeUrl, "/admin/malicious/enable", Map.of());
    }

    public void disableMalicious(String nodeUrl) {
        postAdmin(nodeUrl, "/admin/malicious/disable", Map.of());
    }

    public void configureMalicious(String nodeUrl, String attackType, double probability) {
        postAdmin(nodeUrl, "/admin/malicious/config", Map.of(
                "attackType", attackType,
                "probability", probability
        ));
    }

    private void postAdmin(String nodeUrl, String path, Object payload) {
        try {
            webClient.post()
                    .uri(nodeUrl + path)
                    .bodyValue(payload)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> response.createException())
                    .toBodilessEntity()
                    .block();
        } catch (RuntimeException e) {
            throw mapException(e);
        }
    }

    private CoordinatorException mapException(RuntimeException e) {
        if (e instanceof WebClientResponseException responseException) {
            if (responseException.getStatusCode().value() == 503) {
                return new CoordinatorException(ErrorType.NODE_UNAVAILABLE, "VRF node returned 503", e);
            }
            return new CoordinatorException(ErrorType.INTERNAL_ERROR,
                    "VRF node returned error: " + responseException.getStatusCode().value(), e);
        }

        if (e instanceof WebClientRequestException requestException) {
            Throwable root = Exceptions.unwrap(requestException);
            String message = requestException.getMessage() == null ? "" : requestException.getMessage().toLowerCase();
            if (root instanceof TimeoutException || message.contains("timed out") || message.contains("timeout")) {
                return new CoordinatorException(ErrorType.TIMEOUT, "VRF node timeout", e);
            }
            return new CoordinatorException(ErrorType.NODE_UNAVAILABLE, "VRF node unavailable", e);
        }

        Throwable root = Exceptions.unwrap(e);
        String message = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        if (root instanceof TimeoutException || message.contains("timed out") || message.contains("timeout")) {
            return new CoordinatorException(ErrorType.TIMEOUT, "VRF node timeout", e);
        }

        return new CoordinatorException(ErrorType.INTERNAL_ERROR, "Unexpected node client error", e);
    }

    private void applyDelay(long baseDelayMs, long jitterMs) {
        long delay = baseDelayMs;
        if (jitterMs > 0) {
            delay += ThreadLocalRandom.current().nextLong(jitterMs + 1);
        }
        if (delay <= 0) {
            return;
        }
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CoordinatorException(ErrorType.INTERNAL_ERROR, "Interrupted while applying network delay", e);
        }
    }
}
