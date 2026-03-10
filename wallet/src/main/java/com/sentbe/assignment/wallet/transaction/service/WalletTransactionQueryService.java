package com.sentbe.assignment.wallet.transaction.service;

import com.sentbe.assignment.wallet.transaction.dto.TransactionListResponse;
import com.sentbe.assignment.wallet.transaction.dto.TransactionResponse;
import com.sentbe.assignment.wallet.transaction.repository.WalletTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class WalletTransactionQueryService {

    private final WalletTransactionRepository walletTransactionRepository;

    /**
     * 특정 wallet의 거래 내역을 최신순으로 조회한다.
     *
     * @param walletId 조회 대상 wallet ID
     * @return 거래 내역 목록 (생성 시각 내림차순)
     */
    @Transactional(readOnly = true)
    public TransactionListResponse getTransactions(Long walletId) {
        List<TransactionResponse> transactions = walletTransactionRepository
                .findByWalletIdOrderByCreatedAtDesc(walletId)
                .stream()
                .map(TransactionResponse::from)
                .toList();
        return new TransactionListResponse(transactions);
    }
}
