package com.sentbe.assignment.wallet.idempotency.repository;

import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyKey;
import com.sentbe.assignment.wallet.idempotency.domain.IdempotencyStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, Long> {

    Optional<IdempotencyKey> findByTransactionId(String transactionId);

    List<IdempotencyKey> findAllByStatus(IdempotencyStatus status);
}
