package com.sentbe.assignment.wallet.transaction.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Entity
@Table(
        name = "wallet_transaction",
        indexes = {
                @Index(name = "idx_wallet_transaction_wallet_id", columnList = "wallet_id")
        }
)
@Comment("입출금 내역 테이블")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Comment("거래 PK")
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    @Comment("월렛 ID")
    private Long walletId;

    @Column(name = "transaction_id", nullable = false, length = 100)
    @Comment("일련번호")
    private String transactionId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Comment("거래 타입")
    private TransactionType type;

    @Column(nullable = false, precision = 19, scale = 2)
    @Comment("거래 금액")
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 2)
    @Comment("거래 후 잔액")
    private BigDecimal balanceAfter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Comment("거래 상태")
    private TransactionStatus status;

    @Column(name = "failure_reason", length = 100)
    @Comment("실패 사유")
    private String failureReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    @Comment("거래 생성 시각")
    private Instant createdAt;

    private WalletTransaction(Long walletId, String transactionId, TransactionType type,
                              BigDecimal amount, BigDecimal balanceAfter,
                              TransactionStatus status, String failureReason) {
        this.walletId = walletId;
        this.transactionId = transactionId;
        this.type = type;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
        this.status = status;
        this.failureReason = failureReason;
    }

    public static WalletTransaction success(Long walletId, String transactionId,
                                            BigDecimal amount, BigDecimal balanceAfter) {
        return new WalletTransaction(walletId, transactionId, TransactionType.WITHDRAW,
                amount, balanceAfter, TransactionStatus.SUCCESS, null);
    }

    public static WalletTransaction failed(Long walletId, String transactionId,
                                           BigDecimal amount, BigDecimal balanceAfter,
                                           String failureReason) {
        return new WalletTransaction(walletId, transactionId, TransactionType.WITHDRAW,
                amount, balanceAfter, TransactionStatus.FAILED, failureReason);
    }
}
