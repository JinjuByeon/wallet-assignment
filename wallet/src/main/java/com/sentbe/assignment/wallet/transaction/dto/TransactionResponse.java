package com.sentbe.assignment.wallet.transaction.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.sentbe.assignment.wallet.transaction.domain.WalletTransaction;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
public class TransactionResponse {

    @JsonProperty("transactionId")
    private final String transactionId;

    @JsonProperty("walletId")
    private final Long walletId;

    @JsonProperty("withdrawalAmount")
    private final BigDecimal withdrawalAmount;

    @JsonProperty("balance")
    private final BigDecimal balance;

    @JsonProperty("withdrawalDate")
    private final Instant withdrawalDate;

    private final String type;
    private final String status;
    private final String failureReason;

    private TransactionResponse(WalletTransaction tx) {
        this.transactionId = tx.getTransactionId();
        this.walletId = tx.getWalletId();
        this.withdrawalAmount = tx.getAmount();
        this.balance = tx.getBalanceAfter();
        this.withdrawalDate = tx.getCreatedAt();
        this.type = tx.getType().name();
        this.status = tx.getStatus().name();
        this.failureReason = tx.getFailureReason();
    }

    public static TransactionResponse from(WalletTransaction tx) {
        return new TransactionResponse(tx);
    }
}
