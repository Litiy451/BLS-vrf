package com.example.coordinator.dto;

import jakarta.validation.constraints.Min;

public record DelayRequest(@Min(0) long delayMs) {
}
