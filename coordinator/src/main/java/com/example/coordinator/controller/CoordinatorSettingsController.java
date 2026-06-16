package com.example.coordinator.controller;

import com.example.coordinator.dto.CoordinatorSettingsRequest;
import com.example.coordinator.dto.CoordinatorSettingsResponse;
import com.example.coordinator.service.CoordinatorSettingsService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coordinator/settings")
public class CoordinatorSettingsController {

    private final CoordinatorSettingsService settingsService;

    public CoordinatorSettingsController(CoordinatorSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public CoordinatorSettingsResponse current() {
        return settingsService.current();
    }

    @PostMapping
    public CoordinatorSettingsResponse update(@Valid @RequestBody CoordinatorSettingsRequest request) {
        return settingsService.update(request);
    }
}
