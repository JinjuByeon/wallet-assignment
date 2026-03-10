package com.sentbe.assignment.wallet.withdrawal.controller;

import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawRequest;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawResponse;
import com.sentbe.assignment.wallet.withdrawal.service.WithdrawalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/wallets/{walletId}/withdraw")
@RequiredArgsConstructor
public class WithdrawalController {

    private final WithdrawalService withdrawalService;

    @PostMapping
    public ResponseEntity<WithdrawResponse> withdraw(
            @PathVariable Long walletId,
            @Valid @RequestBody WithdrawRequest request) {
        return ResponseEntity.ok(withdrawalService.withdraw(walletId, request));
    }
}
