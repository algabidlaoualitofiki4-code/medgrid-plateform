# MedGrid Admission Service - Failure Scenarios

## Prerequisites
- All services running: admission-service (8082), telemetry-service, insurance-service
- Postgres on port 5433
- RabbitMQ for outbox pattern

---

## Scenario 1: Telemetry Service Down → Degraded Mode

**Goal:** Prove bed reservation falls back gracefully when telemetry-service is unavailable.

**Steps:**
1. Stop telemetry-service (Ctrl+C or `docker stop`)
2. Run Postman request: `2.1 SCENARIO 1: Telemetry Down`
3. Observe response:
    - HTTP 200 (not 500)
    - Status: `EN_ATTENTE` (not `EN_COURS`)
    - No bedNumber assigned
    - Check admission-service logs: "Telemetry unavailable, falling back to degraded mode"

**Expected Result:**
- Saga continues without blocking
- Bed reservation marked as pending
- No data inconsistency

---

## Scenario 2: Insurance Service Down → 202 Accepted

**Goal:** Prove insurance validation is asynchronous and non-blocking.

**Steps:**
1. Stop insurance-service
2. Run Postman request: `2.2 SCENARIO 2: Insurance Down`
3. Observe response:
    - HTTP 202 Accepted (not 500)
    - Status: `EN_ATTENTE_MUTUELLE`
    - Idempotency-Key returned in response header

**Expected Result:**
- Client receives immediate acknowledgment
- Admission pending insurance validation
- Outbox event queued for retry when insurance comes back

---

## Scenario 3: Idempotency Replay → Same Result

**Goal:** Prove duplicate requests with same Idempotency-Key don't create side effects.

**Steps:**
1. Run Postman request: `2.3 SCENARIO 3` with fixed key `fixed-idempotency-key-12345`
2. Immediately run same request again with same key
3. Compare responses:
    - Both return HTTP 200
    - Same admission ID
    - Same status
    - Check database: only one insurance validation record

**Expected Result:**
- Second call returns cached result
- No duplicate SOAP call to insurance-service
- No duplicate outbox event

---

## Scenario 4: Insurance Rejects → Compensation (Release Bed)

**Goal:** Prove saga compensation releases reserved bed when insurance rejects.

**Steps:**
1. Complete happy path first (reserve bed successfully)
2. Run Postman request: `2.4 SCENARIO 4: REJETE`
3. Observe:
    - Status changes to `REJETE`
    - Check telemetry-service logs: "Bed released" gRPC call
    - Check database: bed_number is null, status is REJETE

**Expected Result:**
- Bed freed for other patients
- Outbox event published for audit
- Admission marked as rejected with reason

---

## Verification Checklist

| Scenario | HTTP Code | Status | Side Effect |
|----------|-----------|--------|-------------|
| 1 | 200 | EN_ATTENTE | None (degraded) |
| 2 | 202 | EN_ATTENTE_MUTUELLE | Outbox event queued |
| 3 | 200 | (cached) | None (idempotent) |
| 4 | 200 | REJETE | Bed released |