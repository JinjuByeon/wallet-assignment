package com.sentbe.assignment.wallet.idempotency.domain;

public enum IdempotencyStatus {

    PROCESSING,
    SUCCESS,
    FAILED
}