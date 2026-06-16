package com.example.coordinator.dto;

import com.example.coordinator.model.CoordinatorMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record VrfRequest(
        @NotBlank String input,
        @NotNull CoordinatorMode mode
) {
}
