package com.sentbe.assignment.wallet.transaction.controller;

import com.sentbe.assignment.wallet.transaction.dto.TransactionListResponse;
import com.sentbe.assignment.wallet.transaction.service.WalletTransactionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets/{walletId}/transactions")
@RequiredArgsConstructor
public class TransactionController {

    private final WalletTransactionQueryService walletTransactionQueryService;

    @GetMapping
    public ResponseEntity<TransactionListResponse> getTransactions(@PathVariable Long walletId) {
        return ResponseEntity.ok(walletTransactionQueryService.getTransactions(walletId));
    }
}
