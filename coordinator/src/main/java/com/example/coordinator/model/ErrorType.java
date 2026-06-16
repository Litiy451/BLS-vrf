package com.example.coordinator.model;

public enum ErrorType {
    NODE_UNAVAILABLE,
    TIMEOUT,
    THRESHOLD_NOT_REACHED,
    INVALID_SHARE,
    INVALID_PROOF,
    PROBABILISTIC_NODE_FAILURE,
    ALL_NODES_FAILED,
    INTERNAL_ERROR
}
