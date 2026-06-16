package com.example.vrfnode.dto;

import jakarta.validation.constraints.NotBlank;

public record VrfRequest(@NotBlank String input) {
}
