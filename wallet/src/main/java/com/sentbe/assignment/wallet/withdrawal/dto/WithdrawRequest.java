package com.sentbe.assignment.wallet.withdrawal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor
public class WithdrawRequest {

    @NotBlank(message = "transactionId는 필수입니다.")
    @Size(max = 100, message = "transactionId는 100자 이하여야 합니다.")
    private String transactionId;

    @NotNull(message = "amount는 필수입니다.")
    @DecimalMin(value = "0.01", message = "amount는 0.01 이상이어야 합니다.")
    private BigDecimal amount;
}
