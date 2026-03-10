package com.sentbe.assignment.wallet.withdrawal.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentbe.assignment.wallet.common.exception.BusinessException;
import com.sentbe.assignment.wallet.common.exception.WalletNotFoundException;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.service.IdempotencyService;
import com.sentbe.assignment.wallet.transaction.domain.WalletTransaction;
import com.sentbe.assignment.wallet.transaction.repository.WalletTransactionRepository;
import com.sentbe.assignment.wallet.wallet.domain.Wallet;
import com.sentbe.assignment.wallet.wallet.repository.WalletRepository;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawRequest;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 출금 트랜잭션을 담당하는 컴포넌트
 */
@Component
@RequiredArgsConstructor
public class WithdrawExecutor {

    private final WalletRepository walletRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final IdempotencyService idempotencyService;
    private final ObjectMapper objectMapper;

    /**
     * PESSIMISTIC_WRITE 락으로 wallet을 선점하고 잔액 차감
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public WithdrawResponse execute(Long walletId, WithdrawRequest request, IdempotencyKey idempotencyKey) {
        Wallet wallet = null;
        try {
            wallet = walletRepository.findByIdForUpdate(walletId)
                    .orElseThrow(WalletNotFoundException::new);

            // wallet 락 획득 후 멱등성 키 재조회 — 동시 요청이 이미 처리를 완료했는지 확인
            IdempotencyKey freshKey = idempotencyService.reload(request.getTransactionId());
            if (freshKey.isCompleted()) {
                return deserializeCompletedResponse(freshKey);
            }

            wallet.withdraw(request.getAmount());

            WalletTransaction tx = WalletTransaction.success(
                    walletId, request.getTransactionId(), request.getAmount(), wallet.getBalance());
            walletTransactionRepository.save(tx);

            WithdrawResponse response = WithdrawResponse.builder()
                    .transactionId(request.getTransactionId())
                    .walletId(walletId)
                    .amount(request.getAmount())
                    .balanceAfter(wallet.getBalance())
                    .status("SUCCESS")
                    .build();

            idempotencyService.markSuccess(idempotencyKey, "200", serialize(response));
            return response;

        } catch (BusinessException e) {
            BigDecimal currentBalance = wallet != null ? wallet.getBalance() : BigDecimal.ZERO;
            WalletTransaction failedTx = WalletTransaction.failed(
                    walletId, request.getTransactionId(), request.getAmount(),
                    currentBalance, e.getMessage());
            walletTransactionRepository.save(failedTx);

            idempotencyService.markFailed(idempotencyKey, "400", e.getMessage());
            throw e;
        }
    }

    private WithdrawResponse deserializeCompletedResponse(IdempotencyKey key) {
        try {
            return objectMapper.readValue(key.getResponseBody(), WithdrawResponse.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private String serialize(WithdrawResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }
}
