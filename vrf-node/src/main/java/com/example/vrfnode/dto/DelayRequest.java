package com.example.vrfnode.dto;

import jakarta.validation.constraints.Min;

public record DelayRequest(@Min(0) long delayMs) {
}
