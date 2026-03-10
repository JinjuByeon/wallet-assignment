package com.sentbe.assignment.wallet.wallet.domain;

import com.sentbe.assignment.wallet.common.exception.InsufficientBalanceException;
import com.sentbe.assignment.wallet.common.exception.InvalidAmountException;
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
@Table(name = "wallet")
@Comment("월렛 잔액 관리 테이블")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Comment("월렛 ID")
    private Long id;

    @Column(nullable = false, precision = 19, scale = 2)
    @Comment("잔액")
    private BigDecimal balance;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    @Comment("생성 시각")
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    @Comment("수정 시각")
    private Instant updatedAt;

    public Wallet(BigDecimal balance) {
        if (balance == null || balance.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("초기 잔액은 0 이상이어야 합니다.");
        }
        this.balance = balance;
    }

    /**
     * 잔액에서 amount를 차감한다. 반드시 PESSIMISTIC_WRITE 락 선점 후 호출해야 한다.
     *
     * @throws InvalidAmountException      amount가 null이거나 0 이하일 시
     * @throws InsufficientBalanceException 잔액 부족 시
     */
    public void withdraw(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException();
        }
        if (this.balance.compareTo(amount) < 0) {
            throw new InsufficientBalanceException();
        }
        this.balance = this.balance.subtract(amount);
    }
}
