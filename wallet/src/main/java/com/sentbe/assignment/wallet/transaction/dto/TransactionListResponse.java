package com.sentbe.assignment.wallet.transaction.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;

@Getter
public class TransactionListResponse {

    private final List<TransactionResponse> transactions;

    public TransactionListResponse(List<TransactionResponse> transactions) {
        this.transactions = List.copyOf(transactions);
    }
}
