#!/usr/bin/env python3
"""Sustain an HTTP telemetry ingestion rate and report persistence and latency."""

import argparse
import concurrent.futures
import json
import math
import os
import statistics
import time
import uuid
from datetime import datetime, timezone
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

MEASUREMENTS = (
    ("HEART_RATE", "bpm", lambda index: 68 + index % 24),
    ("SPO2", "%", lambda index: 96 + index % 4),
    ("BLOOD_PRESSURE_SYS", "mmHg", lambda index: 112 + index % 18),
    ("BLOOD_PRESSURE_DIA", "mmHg", lambda index: 68 + index % 14),
    ("TEMPERATURE", "°C", lambda index: 36.2 + (index % 12) / 10),
)


def send_measurement(url, bed_id, access_token, sequence, timeout):
    vital_type, unit, value_factory = MEASUREMENTS[sequence % len(MEASUREMENTS)]
    body = {
        "bedId": bed_id,
        "patientId": "",
        "type": vital_type,
        "value": value_factory(sequence),
        "unit": unit,
        "measuredAt": datetime.now(timezone.utc).isoformat(),
    }
    headers = {
        "Content-Type": "application/json",
        "X-Correlation-Id": str(uuid.uuid4()),
    }
    if access_token:
        headers["Authorization"] = f"Bearer {access_token}"

    request = Request(url, data=json.dumps(body).encode("utf-8"), headers=headers, method="POST")
    started_at = time.perf_counter()
    try:
        with urlopen(request, timeout=timeout) as response:
            response.read()
            status = response.status
            return (time.perf_counter() - started_at) * 1_000, status == 201, str(status)
    except HTTPError as error:
        error.read()
        return (time.perf_counter() - started_at) * 1_000, False, str(error.code)
    except (TimeoutError, URLError, OSError) as error:
        return (time.perf_counter() - started_at) * 1_000, False, type(error).__name__


def collect_completed(done, latencies, persisted, failures):
    for future in done:
        latency, succeeded, _ = future.result()
        latencies.append(latency)
        if succeeded:
            persisted += 1
        else:
            failures += 1
    return persisted, failures


def percentile95(values):
    if not values:
        return None
    ordered = sorted(values)
    return ordered[max(0, math.ceil(len(ordered) * 0.95) - 1)]


def run_load_test(args):
    started_at = time.monotonic()
    schedule_ends_at = started_at + args.duration_seconds
    next_due = started_at
    interval = 1 / args.rate
    submitted = 0
    persisted = 0
    failures = 0
    latencies = []
    pending = set()
    max_pending = args.concurrency * 2
    access_token = os.environ.get("MEDGRID_ACCESS_TOKEN", "")

    with concurrent.futures.ThreadPoolExecutor(max_workers=args.concurrency) as executor:
        while time.monotonic() < schedule_ends_at:
            now = time.monotonic()
            if now < next_due:
                time.sleep(min(next_due - now, 0.01))
                continue
            if len(pending) >= max_pending:
                done, pending = concurrent.futures.wait(
                    pending, return_when=concurrent.futures.FIRST_COMPLETED
                )
                persisted, failures = collect_completed(done, latencies, persisted, failures)
                continue

            pending.add(
                executor.submit(
                    send_measurement,
                    args.url,
                    args.bed_id,
                    access_token,
                    submitted,
                    args.timeout_seconds,
                )
            )
            submitted += 1
            next_due = started_at + submitted * interval

        schedule_duration = time.monotonic() - started_at
        while pending:
            done, pending = concurrent.futures.wait(
                pending, return_when=concurrent.futures.FIRST_COMPLETED
            )
            persisted, failures = collect_completed(done, latencies, persisted, failures)

    total_duration = time.monotonic() - started_at
    expected_submitted = args.rate * args.duration_seconds
    effective_rate = persisted / total_duration
    submission_rate = submitted / schedule_duration
    target_rate_achieved = (
        submitted >= expected_submitted * 0.95
        and effective_rate >= args.rate * 0.95
        and failures == 0
    )
    result = {
        "target_rate_per_second": args.rate,
        "requested_duration_seconds": args.duration_seconds,
        "schedule_duration_seconds": round(schedule_duration, 3),
        "total_duration_including_drain_seconds": round(total_duration, 3),
        "submitted": submitted,
        "expected_submitted": expected_submitted,
        "persisted_http_201": persisted,
        "failed": failures,
        "submitted_minus_persisted": submitted - persisted,
        "load_window_submission_rate_per_second": round(submission_rate, 2),
        "effective_persisted_rate_per_second": round(effective_rate, 2),
        "target_rate_achieved": target_rate_achieved,
        "mean_request_latency_ms": round(statistics.fmean(latencies), 2) if latencies else None,
        "p95_request_latency_ms": round(percentile95(latencies), 2)
        if latencies
        else None,
        "target_url": args.url,
    }
    print(json.dumps(result, indent=2))
    return 0 if target_rate_achieved and submitted == persisted else 1


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--url",
        default=os.environ.get(
            "TELEMETRY_API_URL", "http://localhost:8080/api/v1/constantes"
        ),
        help="Gateway ingestion endpoint (or set TELEMETRY_API_URL)",
    )
    parser.add_argument(
        "--bed-id",
        default=os.environ.get("TELEMETRY_LOAD_BED_ID", "USI-A-01"),
        help="Bed identifier to attach to generated measurements",
    )
    parser.add_argument("--rate", type=int, default=200, help="Target requests per second")
    parser.add_argument(
        "--duration-seconds", type=int, default=60, help="Sustained test duration"
    )
    parser.add_argument("--concurrency", type=int, default=256)
    parser.add_argument("--timeout-seconds", type=float, default=5)
    args = parser.parse_args()
    if args.rate <= 0 or args.duration_seconds <= 0 or args.concurrency <= 0:
        parser.error("rate, duration-seconds, and concurrency must be positive")
    if args.timeout_seconds <= 0:
        parser.error("timeout-seconds must be positive")
    return args


if __name__ == "__main__":
    raise SystemExit(run_load_test(parse_args()))
