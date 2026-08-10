#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd -- "${SCRIPT_DIR}/../.." && pwd)"
APP_JAR="${ROOT_DIR}/target/axon-saga-choreography-poc-1.0.0.jar"
APP_LOG="${ROOT_DIR}/target/verification-app.log"
APP_PID=""

cleanup() {
  if [[ -n "${APP_PID}" ]] && kill -0 "${APP_PID}" >/dev/null 2>&1; then
    kill "${APP_PID}" >/dev/null 2>&1 || true
    wait "${APP_PID}" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

require_command() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "ERROR: required command '$1' is not available in PATH." >&2
    exit 1
  fi
}

for cmd in docker mvn java curl python3 awk grep; do
  require_command "${cmd}"
done

if ! docker compose version >/dev/null 2>&1; then
  echo "ERROR: Docker Compose v2 is not available." >&2
  exit 1
fi

echo "[1/8] Recreating infrastructure..."
"${SCRIPT_DIR}/reset-infra.sh"

echo "[2/8] Running Maven tests and packaging..."
(
  cd "${ROOT_DIR}"
  mvn clean package
)

echo "[3/8] Starting application..."
java -jar "${APP_JAR}" >"${APP_LOG}" 2>&1 &
APP_PID=$!

for _ in $(seq 1 90); do
  if curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; then
    break
  fi
  if ! kill -0 "${APP_PID}" >/dev/null 2>&1; then
    echo "ERROR: application stopped during startup. See ${APP_LOG}" >&2
    tail -150 "${APP_LOG}" >&2 || true
    exit 1
  fi
  sleep 1
done

if ! curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; then
  echo "ERROR: application did not become healthy. See ${APP_LOG}" >&2
  tail -150 "${APP_LOG}" >&2 || true
  exit 1
fi

echo "[4/8] Verifying Axon/JPA infrastructure..."
required_tables=(domain_event_entry snapshot_event_entry token_entry payment_view)
for table in "${required_tables[@]}"; do
  exists=$(docker exec axon-payments-postgres \
    psql -U payments -d paymentsdb -Atc \
    "select count(*) from information_schema.tables where table_schema='public' and table_name='${table}';" | tr -d '\r')
  if [[ "${exists}" != "1" ]]; then
    echo "ERROR: required table '${table}' was not created." >&2
    tail -150 "${APP_LOG}" >&2 || true
    exit 1
  fi
  echo "  table ${table}: OK"
done

if grep -q "Unknown entity type.*DomainEventEntry" "${APP_LOG}"; then
  echo "ERROR: DomainEventEntry is still missing from the JPA persistence unit." >&2
  tail -150 "${APP_LOG}" >&2 || true
  exit 1
fi

post_payment() {
  local amount="$1"
  local response_file http_code response
  response_file=$(mktemp)
  http_code=$(curl -sS -o "${response_file}" -w '%{http_code}' \
    -X POST http://localhost:8080/payments/v1/payments \
    -H 'Content-Type: application/json' \
    -d "{\"customerId\":\"cus-001\",\"amount\":${amount},\"currency\":\"PEN\"}")
  response=$(cat "${response_file}")
  rm -f "${response_file}"

  if [[ "${http_code}" != "202" ]]; then
    echo "ERROR: POST amount=${amount} returned HTTP ${http_code}: ${response}" >&2
    return 1
  fi

  python3 -c 'import json,sys; print(json.load(sys.stdin)["paymentId"])' <<<"${response}"
}

wait_for_status() {
  local payment_id="$1"
  local expected="$2"
  local body="" status=""

  for _ in $(seq 1 60); do
    body=$(curl -sS "http://localhost:8080/payments/v1/payments/${payment_id}" || true)
    status=$(python3 -c 'import json,sys; d=json.load(sys.stdin); print(d.get("status", ""))' <<<"${body}" 2>/dev/null || true)
    if [[ "${status}" == "${expected}" ]]; then
      echo "  ${payment_id}: ${expected}"
      return 0
    fi
    sleep 1
  done

  echo "ERROR: payment ${payment_id} did not reach ${expected}. Last response: ${body:-<empty>}" >&2
  tail -150 "${APP_LOG}" >&2 || true
  return 1
}

echo "[5/8] Verifying choreography scenarios..."
approved_id=$(post_payment '250.00')
rejected_id=$(post_payment '1500.00')
failed_id=$(post_payment '5500.00')

wait_for_status "${approved_id}" "SETTLED"
wait_for_status "${rejected_id}" "CANCELLED"
wait_for_status "${failed_id}" "FAILED"

echo "[6/8] Verifying Event Store and read model..."
all_payments=$(curl -fsS http://localhost:8080/payments/v1/payments)
count=$(python3 -c 'import json,sys; print(len(json.load(sys.stdin)))' <<<"${all_payments}")
if (( count != 3 )); then
  echo "ERROR: expected exactly 3 rows in payment_view after clean reset, got ${count}." >&2
  exit 1
fi

event_count=$(docker exec axon-payments-postgres \
  psql -U payments -d paymentsdb -Atc \
  "select count(*) from domain_event_entry;" | tr -d '\r')
if (( event_count != 13 )); then
  echo "ERROR: expected exactly 13 Axon domain events after the clean three-scenario run, got ${event_count}." >&2
  exit 1
fi

for payment_id in "${approved_id}" "${rejected_id}" "${failed_id}"; do
  aggregate_events=$(docker exec axon-payments-postgres \
    psql -U payments -d paymentsdb -Atc \
    "select count(*) from domain_event_entry where aggregate_identifier='${payment_id}';" | tr -d '\r')
  if (( aggregate_events <= 0 )); then
    echo "ERROR: no persisted Axon events found for payment aggregate ${payment_id}." >&2
    exit 1
  fi
done

expected_event_counts=$(cat <<'EXPECTED_EVENTS'
FraudApprovedEvent=1
FraudRejectedEvent=1
FundsReleasedEvent=1
FundsReservedEvent=2
PaymentCancelledEvent=1
PaymentCreatedEvent=3
PaymentFailedEvent=1
PaymentFundsReservedEvent=2
PaymentSettledEvent=1
EXPECTED_EVENTS
)

actual_event_counts=$(docker exec axon-payments-postgres \
  psql -U payments -d paymentsdb -Atc \
  "select regexp_replace(payload_type, '^.*\\.', '') || '=' || count(*) from domain_event_entry group by payload_type order by 1;" | tr -d '\r')

if [[ "${actual_event_counts}" != "${expected_event_counts}" ]]; then
  echo "ERROR: persisted Axon event distribution is not the expected choreography." >&2
  echo "Expected:" >&2
  echo "${expected_event_counts}" >&2
  echo "Actual:" >&2
  echo "${actual_event_counts}" >&2
  exit 1
fi

echo "  payment_view rows: ${count}"
echo "  domain_event_entry rows: ${event_count}"
echo "  persisted event distribution: OK"

echo "[7/8] Verifying Kafka publication and per-payment key..."
record_count=0
for _ in $(seq 1 60); do
  offsets=$(docker exec axon-payments-kafka \
    /opt/kafka/bin/kafka-get-offsets.sh \
    --bootstrap-server localhost:29092 \
    --topic payment-domain-events 2>/dev/null || true)
  record_count=$(awk -F: '{total += $3} END {print total + 0}' <<<"${offsets}")
  if (( record_count >= 13 )); then
    break
  fi
  sleep 1
done

if (( record_count != 13 )); then
  echo "ERROR: expected exactly 13 published domain events in Kafka, got ${record_count}." >&2
  tail -150 "${APP_LOG}" >&2 || true
  exit 1
fi

kafka_messages=$(docker exec axon-payments-kafka \
  /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:29092 \
  --topic payment-domain-events \
  --from-beginning \
  --max-messages 13 \
  --timeout-ms 10000 \
  --property print.key=true \
  --property 'key.separator=|' 2>/dev/null)

KAFKA_MESSAGES="${kafka_messages}" python3 - "${approved_id}" "${rejected_id}" "${failed_id}" <<'PYTHON_CHECK'
import json
import os
import sys
from collections import Counter

approved_id, rejected_id, failed_id = sys.argv[1:4]
expected_counts = {approved_id: 5, rejected_id: 6, failed_id: 2}
expected_types = {
    approved_id: {"PaymentCreatedEvent", "FundsReservedEvent", "PaymentFundsReservedEvent", "FraudApprovedEvent", "PaymentSettledEvent"},
    rejected_id: {"PaymentCreatedEvent", "FundsReservedEvent", "PaymentFundsReservedEvent", "FraudRejectedEvent", "FundsReleasedEvent", "PaymentCancelledEvent"},
    failed_id: {"PaymentCreatedEvent", "PaymentFailedEvent"},
}

counts = Counter()
types = {payment_id: set() for payment_id in expected_counts}
lines = [line for line in os.environ.get("KAFKA_MESSAGES", "").splitlines() if line.strip()]
if len(lines) != 13:
    raise SystemExit(f"expected 13 Kafka messages, got {len(lines)}")

for line in lines:
    if "|" not in line:
        raise SystemExit(f"Kafka record does not contain key separator: {line}")
    key, raw = line.split("|", 1)
    envelope = json.loads(raw)
    payment_id = envelope.get("paymentId")
    event_type = envelope.get("eventType")
    if key != payment_id:
        raise SystemExit(f"Kafka key {key} differs from envelope paymentId {payment_id}")
    if payment_id not in expected_counts:
        raise SystemExit(f"unexpected paymentId in Kafka: {payment_id}")
    counts[payment_id] += 1
    types[payment_id].add(event_type)

if dict(counts) != expected_counts:
    raise SystemExit(f"unexpected Kafka per-payment counts: {dict(counts)} != {expected_counts}")
if types != expected_types:
    raise SystemExit(f"unexpected Kafka event types: {types} != {expected_types}")
PYTHON_CHECK

echo "  payment-domain-events records: ${record_count}"
echo "  Kafka key=paymentId and event distribution: OK"

echo "[8/8] Verifying application log..."
if grep -Eq "APPLICATION FAILED TO START|Unknown entity type.*DomainEventEntry|No qualifying bean of type.*KafkaTemplate|NoClassDefFoundError.*ObjectMapper" "${APP_LOG}"; then
  echo "ERROR: a known startup/runtime regression was found in ${APP_LOG}." >&2
  grep -En "APPLICATION FAILED TO START|Unknown entity type.*DomainEventEntry|No qualifying bean of type.*KafkaTemplate|NoClassDefFoundError.*ObjectMapper" "${APP_LOG}" >&2 || true
  exit 1
fi

echo "  no known regression signatures found"
echo
echo "OK: Maven tests, application health, Axon JPA tables/event persistence, three choreography flows, read model and Kafka publication verified."
