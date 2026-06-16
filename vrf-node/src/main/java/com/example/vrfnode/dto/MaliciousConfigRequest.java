package com.example.vrfnode.dto;

import com.example.vrfnode.model.AttackType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record MaliciousConfigRequest(
        @NotNull AttackType attackType,
        @DecimalMin("0.0") @DecimalMax("1.0") double probability
) {
}
