package com.example.coordinator.controller;

import com.example.coordinator.dto.VrfRequest;
import com.example.coordinator.dto.VrfResponse;
import com.example.coordinator.service.CoordinatorService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class VrfApiController {

    private final CoordinatorService coordinatorService;

    public VrfApiController(CoordinatorService coordinatorService) {
        this.coordinatorService = coordinatorService;
    }

    @PostMapping("/vrf")
    public VrfResponse evaluate(@Valid @RequestBody VrfRequest request) {
        return coordinatorService.process(request);
    }
}
