package com.example.coordinator.controller;

import com.example.coordinator.dto.MetricRecordResponse;
import com.example.coordinator.dto.MetricsSummaryResponse;
import com.example.coordinator.service.MetricsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/recent")
    public List<MetricRecordResponse> recent(@RequestParam(defaultValue = "20") int limit) {
        int bounded = Math.max(1, Math.min(limit, 50));
        return metricsService.recent(bounded);
    }

    @GetMapping("/summary")
    public MetricsSummaryResponse summary() {
        return metricsService.summary();
    }

    @PostMapping("/reset")
    public ResponseEntity<Map<String, Object>> reset() {
        metricsService.clear();
        return ResponseEntity.ok(Map.of("reset", true));
    }
}
