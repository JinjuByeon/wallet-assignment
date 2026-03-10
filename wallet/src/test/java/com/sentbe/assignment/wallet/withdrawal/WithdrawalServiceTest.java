package com.sentbe.assignment.wallet.withdrawal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sentbe.assignment.wallet.common.exception.InsufficientBalanceException;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.service.IdempotencyService;
import com.sentbe.assignment.wallet.transaction.domain.WalletTransaction;
import com.sentbe.assignment.wallet.transaction.repository.WalletTransactionRepository;
import com.sentbe.assignment.wallet.wallet.domain.Wallet;
import com.sentbe.assignment.wallet.wallet.repository.WalletRepository;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawRequest;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawResponse;
import com.sentbe.assignment.wallet.withdrawal.service.WithdrawExecutor;
import com.sentbe.assignment.wallet.withdrawal.service.WithdrawalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WithdrawalServiceTest {

    @Mock
    private IdempotencyService idempotencyService;

    @Mock
    private WithdrawExecutor withdrawExecutor;

    @InjectMocks
    private WithdrawalService withdrawalService;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        ReflectionTestUtils.setField(withdrawalService, "objectMapper", objectMapper);
    }

    @Test
    @DisplayName("출금 성공 - WithdrawExecutor에 위임")
    void withdraw_success() {
        // given
        Long walletId = 1L;
        WithdrawRequest request = new WithdrawRequest();
        ReflectionTestUtils.setField(request, "transactionId", "TXN_001");
        ReflectionTestUtils.setField(request, "amount", new BigDecimal("2000.00"));

        IdempotencyKey idempotencyKey = new IdempotencyKey("TXN_001", walletId, new BigDecimal("2000.00"));
        WithdrawResponse expectedResponse = WithdrawResponse.builder()
                .transactionId("TXN_001").walletId(walletId)
                .amount(new BigDecimal("2000.00")).balanceAfter(new BigDecimal("8000.00"))
                .status("SUCCESS").build();

        when(idempotencyService.getOrCreate(anyString(), anyLong(), any())).thenReturn(idempotencyKey);
        when(withdrawExecutor.execute(eq(walletId), eq(request), eq(idempotencyKey))).thenReturn(expectedResponse);

        // when
        WithdrawResponse response = withdrawalService.withdraw(walletId, request);

        // then
        assertThat(response.getStatus()).isEqualTo("SUCCESS");
        assertThat(response.getBalanceAfter()).isEqualByComparingTo(new BigDecimal("8000.00"));
        verify(withdrawExecutor).execute(walletId, request, idempotencyKey);
    }

    @Test
    @DisplayName("잔액 부족 시 InsufficientBalanceException 발생")
    void withdraw_insufficientBalance() {
        // given
        Long walletId = 1L;
        WithdrawRequest request = new WithdrawRequest();
        ReflectionTestUtils.setField(request, "transactionId", "TXN_002");
        ReflectionTestUtils.setField(request, "amount", new BigDecimal("20000.00"));

        IdempotencyKey idempotencyKey = new IdempotencyKey("TXN_002", walletId, new BigDecimal("20000.00"));

        when(idempotencyService.getOrCreate(anyString(), anyLong(), any())).thenReturn(idempotencyKey);
        when(withdrawExecutor.execute(any(), any(), any())).thenThrow(new InsufficientBalanceException());

        // when & then
        assertThatThrownBy(() -> withdrawalService.withdraw(walletId, request))
                .isInstanceOf(InsufficientBalanceException.class);
    }

    @Test
    @DisplayName("동일 transactionId 중복 요청 시 동일 응답 반환")
    void withdraw_idempotent() throws Exception {
        // given
        Long walletId = 1L;
        WithdrawRequest request = new WithdrawRequest();
        ReflectionTestUtils.setField(request, "transactionId", "TXN_003");
        ReflectionTestUtils.setField(request, "amount", new BigDecimal("2000.00"));

        WithdrawResponse savedResponse = WithdrawResponse.builder()
                .transactionId("TXN_003").walletId(walletId)
                .amount(new BigDecimal("2000.00")).balanceAfter(new BigDecimal("8000.00"))
                .status("SUCCESS").build();

        IdempotencyKey completedKey = new IdempotencyKey("TXN_003", walletId, new BigDecimal("2000.00"));
        completedKey.markSuccess("200", objectMapper.writeValueAsString(savedResponse));

        when(idempotencyService.getOrCreate(anyString(), anyLong(), any())).thenReturn(completedKey);

        // when
        WithdrawResponse response = withdrawalService.withdraw(walletId, request);

        // then
        assertThat(response.getTransactionId()).isEqualTo("TXN_003");
        assertThat(response.getStatus()).isEqualTo("SUCCESS");
        // 실제 출금은 수행되지 않음
        verify(withdrawExecutor, never()).execute(anyLong(), any(), any());
    }
}
