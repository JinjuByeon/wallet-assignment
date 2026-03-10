package com.sentbe.assignment.wallet.withdrawal.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.service.IdempotencyService;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawRequest;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WithdrawalService {

    private final IdempotencyService idempotencyService;
    private final WithdrawExecutor withdrawExecutor;
    private final ObjectMapper objectMapper;

    /**
     * 멱등성 키를 선점한 뒤 출금 처리한다. 이미 완료된 요청이면 저장된 응답을 그대로 반환한다.
     */
    public WithdrawResponse withdraw(Long walletId, WithdrawRequest request) {
        // 1. 멱등성 키 선점
        IdempotencyKey idempotencyKey = idempotencyService.getOrCreate(
                request.getTransactionId(), walletId, request.getAmount());

        // 2. 이미 처리 완료된 요청이면 저장된 응답 반환
        if (idempotencyKey.isCompleted()) {
            return deserializeResponse(idempotencyKey.getResponseBody());
        }

        // 3. 실제 출금 처리
        return withdrawExecutor.execute(walletId, request, idempotencyKey);
    }

    private WithdrawResponse deserializeResponse(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, WithdrawResponse.class);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
