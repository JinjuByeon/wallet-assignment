# 월렛 동시 출금 및 잔액 무결성 보장 시스템

## 1. 프로젝트 개요

본 프로젝트는 동시성 제어와 멱등성을 고려하여 월렛 출금 시 잔액 무결성을 보장하는 백엔드 시스템을 구현하는 것을 목표로 한다.

- 동시성 제어
- transactionId 기반 멱등성 보장 (중복 요청 처리)
- 거래내역 저장 및 조회

## 2. 기술 스택

| 기술 | 버전     |
|------|--------|
| Java | 17     |
| Spring Boot | 3.5.11 |
| Spring Data JPA | -      |
| MySQL | 8.0    |
| Docker Compose | -      |
| JUnit 5 | -      |

## 3. 실행 방법

### Docker MySQL 실행
```bash
docker compose up -d
docker compose ps
```

### 애플리케이션 실행
```bash
# Windows
./gradlew.bat bootRun

# macOS / Linux
./gradlew bootRun
```

## 4. DB 설정

| 항목 | 값           |
|------|-------------|
| Host | localhost   |
| Port | 3307        |
| Database | wallet      |
| Username | wallet-test |
| Password | test123     |

## 5. 초기 데이터

애플리케이션 시작 시 `data.sql`이 자동 실행되어 아래 데이터가 삽입됩니다.

| walletId | balance |
|----------|---------|
| 1 | 10,000.00 |

## 6. API 명세

### 출금 API
- **POST** `/api/v1/wallets/{walletId}/withdraw`

**Request Body:**
```json
{
  "transactionId": "TXN_UUID_12345",
  "amount": 2000
}
```

**Success Response (200):**
```json
{
  "transactionId": "TXN_UUID_12345",
  "walletId": 1,
  "amount": 2000.00,
  "balanceAfter": 8000.00,
  "status": "SUCCESS"
}
```

**Failure Response (409):**
```json
{
  "code": "INSUFFICIENT_BALANCE",
  "message": "잔액이 부족합니다.",
  "timestamp": "2026-03-10T10:00:00Z"
}
```

### 거래내역 조회 API
- **GET** `/api/v1/wallets/{walletId}/transactions`

**Response (200):**
```json
{
  "transactions": [
    {
        "type": "WITHDRAW",
        "status": "SUCCESS",
        "failureReason": null,
        "transactionId": "TXN_UUID_12345",
        "walletId": 1,
        "withdrawalAmount": 2000.00,
        "balance": 8000.00,
        "withdrawalDate": "2026-03-10T10:00:00Z"
     }
  ]
}
```

## 7. 핵심 설계 결정

### PESSIMISTIC_WRITE 선택 이유
- 동일 wallet에 대한 동시 출금 요청에서 Lost Update 문제를 방지
- Optimistic Lock(버전 충돌 후 재시도) 방식보다 금융 도메인에서 예측 가능한 처리 흐름 제공
- wallet 단위 row lock이므로 다른 wallet 간 요청은 병렬 처리 가능

### 멱등성 처리 방식
1. 출금 요청 시작 전에 `idempotency_key` 테이블에 `PROCESSING` 상태로 INSERT 시도
2. `transaction_id`에 unique constraint를 두어 중복 요청 차단
3. 이미 존재하는 row가 있다면 기존 상태 확인
   - `SUCCESS` / `FAILED`: 저장된 `response_body`를 그대로 반환
   - `PROCESSING`: 현재 요청이 최초 요청이므로 실제 출금 처리 진행
4. 출금 처리 완료 후 상태를 `SUCCESS` 또는 `FAILED`로 상태 갱신

#### 중복 요청 처리 방식

동일 `transactionId` 요청이 거의 동시에 들어오는 경우, 두 요청 모두 처음에는 `PROCESSING` 상태를 볼 수 있다.  
이때 `PROCESSING` 상태만 보고 즉시 예외를 반환하면, 실제로는 동일 요청의 정상 재시도임에도 불필요하게 실패 처리될 수 있다.

이를 방지하기 위해 실제 출금 로직에서는 `wallet` row에 대해 `PESSIMISTIC_WRITE` 락을 획득한 뒤, `idempotency_key`를 DB에서 다시 조회하여 최신 상태를 확인하도록 구현했다.

처리 흐름은 다음과 같다.

1. 요청 A가 `PROCESSING` 상태의 멱등성 키를 생성하고 출금 처리 진행
2. 요청 B가 거의 동시에 들어와 동일 키를 조회하지만, 아직 완료되지 않았으므로 대기 상태로 진입
3. 요청 A가 출금을 완료하고 `SUCCESS`로 상태를 변경한 뒤 커밋
4. 요청 B는 `wallet` 락 획득 후 `idempotency_key`를 다시 조회
5. 이미 `SUCCESS`로 변경된 상태를 확인하면 실제 출금은 수행하지 않고 저장된 응답을 그대로 반환

즉, `wallet` 락을 잡은 상태에서 멱등성 키를 다시 읽는 방식으로 중복 출금을 방지했다.  

#### 운영 보완 사항

출금 처리 중 서버가 비정상 종료되면 `idempotency_key`가 `PROCESSING` 상태로 남을 수 있다.  
이를 방지하기 위해 애플리케이션 시작 시 `@EventListener(ApplicationReadyEvent.class)`를 사용하여, 이전 실행 중 비정상 종료로 인해 남아 있는 `PROCESSING` 상태의 키를 `FAILED`로 전환하도록 했다.

이를 통해 재시작 이후 동일 `transactionId` 요청이 들어와도 영구 대기 상태에 빠지지 않고, 실패 응답으로 정리된 상태를 기준으로 후속 처리가 가능하도록 보완했다.

## 8. 동시성 제어 트레이드오프

| 방식 | 장점 | 단점 |
|------|------|------|
| Pessimistic Lock | 충돌 방지 보장, 구현 단순 | 락 경합 시 처리 지연 가능 |
| Optimistic Lock | 락이 없어 대기 없음 | 충돌 시 재시도 필요 |
| Redis 분산 락 | DB 락 경합 감소, 확장성 유리 | 인프라 복잡도 증가 |

**선택: Pessimistic Lock**
이번 구현에서는 데이터 정합성을 최우선으로 고려하여 Pessimistic Lock을 선택했습니다.
- 출금은 금전 거래이므로 잔액 무결성이 가장 중요
- wallet row 단위로 락이 걸리므로 동일 wallet에 대한 요청만 직렬화
- DB 트랜잭션 내에서 잔액 검증과 차감을 안전하게 처리 가능

## 9. 현재 구현의 우려사항 및 대책

### 9.1 Pessimistic Lock 사용 시 고려할 점
이번 구현에서는 Wallet row에 대해 Pessimistic Lock(SELECT ... FOR UPDATE)을 사용해 동시 출금을 안전하게 처리하도록 했다.
다만 이 방식에는 다음과 같은 운영상 고려할 점이 있다.

**우려사항**

같은 wallet에 대한 요청이 동시에 많이 들어오면,
다른 트랜잭션들은 해당 row의 락이 풀릴 때까지 순서대로 대기하게 된다.
이 경우 요청이 많아질수록 처리 속도가 느려질 수 있다.

또한 MySQL(InnoDB)의 경우 기본적으로 50초 동안 락을 기다리다가 실패하게 되는데,
현재 구현에서는 LockTimeoutException 발생 시 별도의 처리를 하고 있지 않다.

추가로 서비스가 여러 WAS 인스턴스로 확장되는 경우에도
DB의 행(row) 락 자체는 정상적으로 동작하지만,
모든 쓰기 요청이 하나의 DB 마스터로 집중되기 때문에
DB가 병목이 될 가능성이 있다.

**대책**

| 대책 | 설명 |
|------|------|
| Redis 분산 락 | DB row lock 대신 Redis SET NX PX 기반 분산 락을 사용하면 DB에 대한 락 경쟁을 줄일 수 있다 |
| LockTimeoutException 처리 | @ExceptionHandler를 통해 락 대기 초과 시 503 응답 또는 재시도 안내를 제공 |
| Lock Timeout 설정 | `spring.jpa.properties.jakarta.persistence.lock.timeout` 설정으로 빠르게 실패하도록 조정 가능 |

---

## 10. 테스트 방법

```bash
./gradlew clean test
```

### 단위 테스트 (`WithdrawalServiceTest`)
- 출금 성공
- 잔액 부족 시 예외 발생
- 중복 transactionId 멱등성 처리

### 동시성 테스트 (`ConcurrencyTest`)
- 초기 잔액 10,000, 스레드 10개, 각 2,000 동시 출금
- 기대: 성공 5건, 실패 5건, 최종 잔액 0

## 11. 동시성 테스트 결과 요약

### 11.1 테스트 시나리오 (`ConcurrencyTest.java`)

동일한 Wallet에 대해 10개 스레드가 동시에 출금 요청을 보낼 때 잔액 무결성이 보장되는지 검증하는 통합 테스트이다.

| 항목 | 값 |
|------|-----|
| 초기 잔액 | 10,000.00 |
| 스레드 수 | 10 |
| 건당 출금액 | 2,000.00 |
| 총 요청액 | 20,000.00 |

**모든 스레드가 동시에 시작되도록 `CountDownLatch` 3개를 활용한다:**

```java
CountDownLatch readyLatch = new CountDownLatch(threadCount);  // 전 스레드 준비 대기
CountDownLatch startLatch = new CountDownLatch(1);            // 동시 출발 신호
CountDownLatch doneLatch  = new CountDownLatch(threadCount);  // 전 스레드 완료 대기

for (int i = 0; i < threadCount; i++) {
    executor.submit(() -> {
        WithdrawRequest request = new WithdrawRequest();
        ReflectionTestUtils.setField(request, "transactionId", UUID.randomUUID().toString());
        ReflectionTestUtils.setField(request, "amount", withdrawAmount);

        readyLatch.countDown();   // 준비 완료 신호
        startLatch.await();       // 모든 스레드가 준비될 때까지 대기

        withdrawalService.withdraw(walletId, request);
        successCount.incrementAndGet();
        // ...
    });
}

readyLatch.await();   // 모든 스레드 준비 확인
startLatch.countDown(); // 동시 출발
doneLatch.await();    // 모든 스레드 완료 대기
```

각 스레드는 고유한 `transactionId`(UUID)를 사용하므로 멱등성 키 충돌 없이 독립적으로 경쟁한다.

---

### 11.2 구현 기법이 동시성 문제를 해결하는 원리

#### PESSIMISTIC_WRITE (`SELECT ... FOR UPDATE`)

`WalletRepository.findByIdForUpdate()`에서 비관적 쓰기 락을 획득한다:

```java
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT w FROM Wallet w WHERE w.id = :walletId")
Optional<Wallet> findByIdForUpdate(@Param("walletId") Long walletId);
```

`WithdrawExecutor.execute()` 내에서 이 메서드가 호출되면, MySQL은 해당 wallet row에 `SELECT ... FOR UPDATE`를 실행한다. 이로 인해 한 트랜잭션이 락을 보유하는 동안 나머지 9개 트랜잭션은 대기(block) 상태가 된다. 락을 획득한 순서대로 최신 잔액을 읽어 순차적으로 처리한다.

---

### 11.3 시나리오별 결과 비교

| 시나리오 | 성공 건수 | 실패 건수 | 최종 잔액 | 무결성 |
|---------|----------|----------|----------|--------|
| **PESSIMISTIC_WRITE 적용** (현재 구현) | 5 | 5 | 0 | 보장 |
| 락 없음 — Hibernate JPA (Absolute UPDATE) | 1 ~ 10 (불확정) | 불확정 | 8000 (Lost Update) | 깨짐 |
| 락 없음 — Native SQL (Relative UPDATE) | 10 (모두 성공) | 0 | -10,000 (Overdraft) | 깨짐 |

**Lost Update 발생 이유 (락 없음 + Hibernate)**

Hibernate는 엔티티 변경 감지(Dirty Checking) 시 변경된 필드를 절대값으로 UPDATE한다:

```sql
-- Hibernate가 생성하는 SQL (SET balance = 확정값)
UPDATE wallet SET balance = 8000 WHERE id = 1;
```

10개 스레드 모두 잔액 10,000을 스냅샷으로 읽고 8,000을 계산한다. 잔액 검증도 모두 통과한다. 마지막으로 커밋되는 트랜잭션이 balance = 8,000으로 덮어쓰므로 실제 출금은 1건 분량만 반영된다(Lost Update).

**Overdraft 발생 이유 (락 없음 + 상대값 Native SQL)**

```sql
-- 상대값 UPDATE: DB가 현재 값에서 차감
UPDATE wallet SET balance = balance - 2000 WHERE id = 1;
```

잔액 검증은 스냅샷(10,000)을 보고 모두 통과하지만, 실제 차감은 DB 현재 값 기준으로 누적 적용된다. 결과적으로 10,000 - (2,000 × 10) = -10,000이 된다.

---

### 11.4 실제 테스트 검증 결과

#### PESSIMISTIC_WRITE 적용 (현재 구현 — 정상)

```
============== 동시성 테스트 결과 ==============
성공           = 5
잔액부족 실패  = 5
예상치 못한 오류 = 0
최종잔액       = 0.00
총 출금 금액   = 10000.00
==============================================
```

`ConcurrencyTest`의 검증 어서션:

```java
assertThat(successCount.get()).isEqualTo(5);          // 정확히 5건 성공
assertThat(insufficientCount.get()).isEqualTo(5);     // 정확히 5건 잔액 부족
assertThat(unexpectedErrorCount.get()).isZero();       // 예상 밖 예외 없음
assertThat(finalWallet.getBalance())
        .isEqualByComparingTo(BigDecimal.ZERO);        // 최종 잔액 정확히 0
assertThat(successTxCount).isEqualTo(5);              // DB에 SUCCESS 거래 5건
```

---

#### 락 제거 시 — Lost Update (Hibernate JPA, 절대값 UPDATE)

`findByIdForUpdate()` 대신 일반 `findById()`를 사용하면 아래와 같이 동작한다.

10개 스레드가 모두 초기 잔액 10,000을 스냅샷으로 읽고 각자 8,000을 계산한다. 잔액 검증(≥ 2,000)도 모두 통과한다. Hibernate는 변경된 값을 절대값으로 UPDATE하므로 마지막에 커밋되는 트랜잭션이 다른 모든 트랜잭션의 결과를 덮어쓴다.

```
============== 동시성 테스트 결과 ==============
성공 = 10
잔액부족 실패 = 0
최종잔액 = 8000.00
총 출금 금액 = 20000.00
unexpectedErrorCount = 0
==============================================
```

- **기대**: 성공 5건, 최종 잔액 0
- **실제**: 성공 10건, 최종 잔액 8,000 → **잔액 무결성 위반**

---

위 시나리오 비교를 통해 PESSIMISTIC_WRITE가 "성공 5건 / 잔액 부족 5건 / 최종 잔액 0"이라는 정확한 결과를 보장함을 입증했습니다.

