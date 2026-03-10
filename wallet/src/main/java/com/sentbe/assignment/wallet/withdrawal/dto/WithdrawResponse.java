package com.sentbe.assignment.wallet.withdrawal.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

import java.math.BigDecimal;

@Getter
@Builder
@Jacksonized
public class WithdrawResponse {

    private String transactionId;
    private Long walletId;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String status;
}
