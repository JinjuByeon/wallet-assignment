package com.sentbe.assignment.wallet.idempotency.service;

import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyStatus;
import com.sentbe.assignment.wallet.idempotency.repository.IdempotencyKeyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 서버 재시작 시 잔류 PROCESSING 상태 멱등성 키를 FAILED로 전환한다.
 *
 * <p>정상 종료가 아닌 크래시로 인해 PROCESSING이 남은 경우, 재시작 직후 처리 중인 요청이
 * 없음이 보장되는 시점에 일괄 정리한다. 클라이언트는 재시도 시 FAILED 응답을 받고 새 요청을 보낼 수 있다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyStartupCleaner {

    private final IdempotencyKeyRepository idempotencyKeyRepository;

    @Transactional
    @EventListener(ApplicationReadyEvent.class)
    public void cleanupStaleProcessingKeys() {
        List<IdempotencyKey> staleKeys = idempotencyKeyRepository.findAllByStatus(IdempotencyStatus.PROCESSING);

        if (staleKeys.isEmpty()) {
            return;
        }

        staleKeys.forEach(key -> key.markFailed("500", "서버 재시작으로 인해 처리가 중단되었습니다."));
        idempotencyKeyRepository.saveAll(staleKeys);

        log.warn("[IdempotencyStartupCleaner] 잔류 PROCESSING 키 {}건을 FAILED로 전환했습니다.", staleKeys.size());
    }
}
