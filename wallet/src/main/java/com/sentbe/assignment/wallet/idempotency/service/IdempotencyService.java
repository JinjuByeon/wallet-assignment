package com.sentbe.assignment.wallet.idempotency.service;

import com.sentbe.assignment.wallet.common.exception.BusinessException;
import com.sentbe.assignment.wallet.common.exception.ErrorCode;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.repository.IdempotencyKeyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyKeyRepository idempotencyKeyRepository;

    /**
     * transactionId로 멱등성 키를 선점(PROCESSING INSERT)하거나 기존 키를 반환한다.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdempotencyKey getOrCreate(String transactionId, Long walletId, BigDecimal amount) {
        Optional<IdempotencyKey> existing = idempotencyKeyRepository.findByTransactionId(transactionId);
        if (existing.isPresent()) {
            validateConflict(existing.get(), walletId, amount);
            return existing.get();
        }
        try {
            IdempotencyKey newKey = new IdempotencyKey(transactionId, walletId, amount);
            return idempotencyKeyRepository.saveAndFlush(newKey);
        } catch (DataIntegrityViolationException e) {
            // 동시 요청으로 unique 제약 위반 -> 이미 저장된 row 반환
            return idempotencyKeyRepository.findByTransactionId(transactionId)
                    .orElseThrow(() -> new IllegalStateException("멱등성 키 조회 실패"));
        }
    }

    private void validateConflict(IdempotencyKey existing, Long walletId, BigDecimal amount) {
        if (!existing.getWalletId().equals(walletId) || existing.getAmount().compareTo(amount) != 0) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_CONFLICT);
        }
    }

    /**
     * transactionId로 멱등성 키를 DB에서 재조회한다.
     * wallet 락 획득 후 호출하여 다른 스레드가 이미 완료했는지 재확인(Double-Check)하는 용도.
     */
    @Transactional
    public IdempotencyKey reload(String transactionId) {
        return idempotencyKeyRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new IllegalStateException("멱등성 키를 찾을 수 없습니다: " + transactionId));
    }

    /** 멱등성 키 상태를 SUCCESS로 갱신하고 응답 바디 저장 */
    @Transactional
    public void markSuccess(IdempotencyKey key, String responseCode, String responseBody) {
        key.markSuccess(responseCode, responseBody);
        idempotencyKeyRepository.save(key);
    }

    /** 멱등성 키 상태를 FAILED로 갱신하고 실패 사유 저장 */
    @Transactional
    public void markFailed(IdempotencyKey key, String responseCode, String responseBody) {
        key.markFailed(responseCode, responseBody);
        idempotencyKeyRepository.save(key);
    }
}
