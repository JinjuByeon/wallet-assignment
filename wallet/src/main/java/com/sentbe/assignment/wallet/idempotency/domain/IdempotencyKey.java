package com.sentbe.assignment.wallet.idempotency.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Entity
@Table(
        name = "idempotency_key",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_idempotency_key_transaction_id", columnNames = "transaction_id")
        },
        indexes = {
                @Index(name = "idx_idempotency_key_wallet_id", columnList = "wallet_id")
        }
)
@Comment("멱등성 보장용 요청 키 테이블")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Comment("멱등성 키 PK")
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 100)
    @Comment("클라이언트가 보낸 거래 ID")
    private String transactionId;

    @Column(name = "wallet_id", nullable = false)
    @Comment("월렛 ID")
    private Long walletId;

    @Column(nullable = false, precision = 19, scale = 2)
    @Comment("출금 요청 금액")
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Comment("멱등 요청 처리 상태")
    private IdempotencyStatus status;

    @Column(name = "response_code", length = 50)
    @Comment("응답 코드")
    private String responseCode;

    @Lob
    @Column(name = "response_body")
    @Comment("응답 바디(JSON 문자열)")
    private String responseBody;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    @Comment("생성 시각")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    @Comment("수정 시각")
    private Instant updatedAt;

    public IdempotencyKey(String transactionId, Long walletId, BigDecimal amount) {
        validate(transactionId, walletId, amount);
        this.transactionId = transactionId;
        this.walletId = walletId;
        this.amount = amount;
        this.status = IdempotencyStatus.PROCESSING;
    }

    public void markSuccess(String responseCode, String responseBody) {
        this.status = IdempotencyStatus.SUCCESS;
        this.responseCode = responseCode;
        this.responseBody = responseBody;
    }

    public void markFailed(String responseCode, String responseBody) {
        this.status = IdempotencyStatus.FAILED;
        this.responseCode = responseCode;
        this.responseBody = responseBody;
    }

    public boolean isCompleted() {
        return this.status == IdempotencyStatus.SUCCESS || this.status == IdempotencyStatus.FAILED;
    }

    public boolean isProcessing() {
        return this.status == IdempotencyStatus.PROCESSING;
    }

    private void validate(String transactionId, Long walletId, BigDecimal amount) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("transactionId는 필수입니다.");
        }
        if (walletId == null || walletId <= 0) {
            throw new IllegalArgumentException("walletId는 1 이상이어야 합니다.");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount는 0보다 커야 합니다.");
        }
    }
}
