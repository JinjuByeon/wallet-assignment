package com.sentbe.assignment.wallet.withdrawal;

import com.sentbe.assignment.wallet.common.exception.InsufficientBalanceException;
import com.sentbe.assignment.wallet.idempotency.repository.IdempotencyKeyRepository;
import com.sentbe.assignment.wallet.transaction.domain.TransactionStatus;
import com.sentbe.assignment.wallet.transaction.repository.WalletTransactionRepository;
import com.sentbe.assignment.wallet.wallet.domain.Wallet;
import com.sentbe.assignment.wallet.wallet.repository.WalletRepository;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawRequest;
import com.sentbe.assignment.wallet.withdrawal.dto.WithdrawResponse;
import com.sentbe.assignment.wallet.withdrawal.service.WithdrawalService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ConcurrencyTest {

    @Autowired
    private WithdrawalService withdrawalService;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private WalletTransactionRepository walletTransactionRepository;

    @Autowired
    private IdempotencyKeyRepository idempotencyKeyRepository;

    private Long walletId;

    @BeforeEach
    void setUp() {
        Wallet wallet = new Wallet(new BigDecimal("10000.00"));
        wallet = walletRepository.save(wallet);
        walletId = wallet.getId();
    }

    @AfterEach
    void tearDown() {
        walletTransactionRepository.deleteAll();
        idempotencyKeyRepository.deleteAll();
        walletRepository.deleteById(walletId);
    }

    @Test
    @DisplayName("동시 출금 테스트 - 성공 5건, 실패 5건, 최종 잔액 0")
    void concurrentWithdraw_pessimisticLock() throws Exception {

        int threadCount = 10;
        BigDecimal withdrawAmount = new BigDecimal("2000.00");
        BigDecimal initialBalance = new BigDecimal("10000.00");

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        CountDownLatch readyLatch = new CountDownLatch(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger insufficientCount = new AtomicInteger();
        AtomicInteger unexpectedErrorCount = new AtomicInteger();

        for (int i = 0; i < threadCount; i++) {

            executor.submit(() -> {
                try {

                    WithdrawRequest request = new WithdrawRequest();
                    ReflectionTestUtils.setField(request, "transactionId", UUID.randomUUID().toString());
                    ReflectionTestUtils.setField(request, "amount", withdrawAmount);

                    readyLatch.countDown();
                    startLatch.await();

                    withdrawalService.withdraw(walletId, request);
                    successCount.incrementAndGet();

                } catch (InsufficientBalanceException e) {
                    insufficientCount.incrementAndGet();
                } catch (Exception e) {
                    unexpectedErrorCount.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        readyLatch.await();
        startLatch.countDown();
        doneLatch.await();

        executor.shutdown();
        executor.awaitTermination(5, TimeUnit.SECONDS);

        Wallet finalWallet = walletRepository.findById(walletId).orElseThrow();

        BigDecimal totalWithdrawn =
                withdrawAmount.multiply(BigDecimal.valueOf(successCount.get()));

        System.out.println("============== 동시성 테스트 결과 ==============");
        System.out.println("성공 = " + successCount.get());
        System.out.println("잔액부족 실패 = " + insufficientCount.get());
        System.out.println("최종잔액 = " + finalWallet.getBalance());
        System.out.println("총 출금 금액 = " + totalWithdrawn);
        System.out.println("unexpectedErrorCount = " + unexpectedErrorCount.get());
        System.out.println("==============================================");

        assertThat(successCount.get()).isEqualTo(5);
        assertThat(insufficientCount.get()).isEqualTo(5);
        assertThat(unexpectedErrorCount.get()).isZero();

        assertThat(finalWallet.getBalance())
                .isEqualByComparingTo(BigDecimal.ZERO);

        assertThat(totalWithdrawn.compareTo(initialBalance)).isLessThanOrEqualTo(0);

        long successTxCount =
                walletTransactionRepository.countByWalletIdAndStatus(walletId, TransactionStatus.SUCCESS);

        assertThat(successTxCount).isEqualTo(5);
    }
}
