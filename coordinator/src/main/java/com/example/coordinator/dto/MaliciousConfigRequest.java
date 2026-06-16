package com.example.coordinator.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

public record MaliciousConfigRequest(
        @NotBlank String attackType,
        @DecimalMin("0.0") @DecimalMax("1.0") double probability
) {
}
