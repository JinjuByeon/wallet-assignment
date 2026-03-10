package com.sentbe.assignment.wallet.transaction.repository;

import com.sentbe.assignment.wallet.transaction.domain.TransactionStatus;
import com.sentbe.assignment.wallet.transaction.domain.WalletTransaction;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {

    List<WalletTransaction> findByWalletIdOrderByCreatedAtDesc(Long walletId, Pageable pageable);

    List<WalletTransaction> findByWalletIdOrderByCreatedAtDesc(Long walletId);

    long countByWalletIdAndStatus(Long walletId, TransactionStatus transactionStatus);
}
