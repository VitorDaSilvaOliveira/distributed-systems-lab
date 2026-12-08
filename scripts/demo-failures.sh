#!/usr/bin/env bash
# Step #3: what the platform does with failures and duplicates, measured, as a Markdown report.
#
# Usage: scripts/demo-failures.sh [REPORT.md]
#        ORDERS=100 FLAKY=30 DUPLICATES=10 BEFORE=v0.5.1 by default (BEFORE= to skip the comparison)
#
# The same input goes to the platform:
#   - ORDERS orders through the gateway: FLAKY of them from "flaky-N" customers (the simulated payment
#     gateway fails once for them) and one from "poison" (it fails every time);
#   - DUPLICATES of those orders published again with a new event id, as a producer retry would;
#   - one malformed message.
# Then it waits for the queues to drain and counts what each service did.
#
# With BEFORE set, the same input first goes to that release, built from a temporary git worktree:
# no retry queues, no DLQ, no deduplication (and no simulated failures: "flaky" and "poison" are plain
# customers there).
#
# Requires: Docker with Compose, curl, git.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

ORDERS="${ORDERS:-100}"
FLAKY="${FLAKY:-30}"
DUPLICATES="${DUPLICATES:-10}"
BEFORE="${BEFORE-v0.5.1}"
REPORT="${1:-}"
API="http://localhost:8080"
RABBIT="http://localhost:15672/api"

log() { echo ">> $*" >&2; }
now_ms() { date +%s%3N; }
seconds() { awk -v ms="$1" 'BEGIN { printf "%.1f s", ms / 1000 }'; }
uuid() { printf '%04x%04x-%04x-4%03x-a%03x-%04x%04x%04x\n' $RANDOM $RANDOM $RANDOM $((RANDOM % 4096)) $((RANDOM % 4096)) $RANDOM $RANDOM $RANDOM; }

# Every helper runs against the platform in $DIR (this checkout, or the BEFORE worktree).
dc() { docker compose --project-directory "$DIR" -f "$DIR/docker-compose.yml" -p "$PROJECT" "$@"; }
# Messages in a queue (ready + unacked), straight from the broker; "-" if the queue does not exist.
queue() { dc exec -T rabbitmq rabbitmqctl -q list_queues name "${2:-messages}" | awk -v q="$1" '$1 == q { print $2; f = 1 } END { if (!f) print "-" }'; }
# Log lines of a service (all its replicas) matching a pattern.
count() { dc logs --no-log-prefix "$1" 2>/dev/null | grep -c "$2" || true; }
sql() { dc exec -T mysql mysql -ulab -plab payments -N -e "$1" 2>/dev/null; }

publish() { # routing key, JSON body
  local body
  body="$(printf '%s' "$2" | sed 's/\\/\\\\/g; s/"/\\"/g')"
  curl -sf -o /dev/null -u lab:lab -H 'Content-Type: application/json' -X POST "$RABBIT/exchanges/%2F/orders/publish" \
    -d "{\"routing_key\":\"$1\",\"payload\":\"$body\",\"payload_encoding\":\"string\",\"properties\":{\"content_type\":\"application/json\",\"type\":\"OrderCreated.v1\"}}"
}

start() {
  log "[$LABEL] starting the platform"
  dc down >/dev/null 2>&1
  dc up -d --build >/dev/null 2>&1
  for _ in $(seq 1 120); do
    if [ "$(curl -s -m 3 -o /dev/null -w '%{http_code}' "$API/api/orders")" = 200 ] &&
      [ "$(queue payment.order-created consumers)" -ge 1 ] 2>/dev/null &&
      [ "$(queue notification.order-created consumers)" -ge 1 ] 2>/dev/null; then
      return
    fi
    sleep 2
  done
  echo "error: the platform did not start" >&2
  exit 1
}

send_input() {
  log "[$LABEL] $ORDERS orders ($FLAKY flaky, 1 poison), $DUPLICATES duplicated events, 1 malformed message"
  local customer
  for i in $(seq 1 "$ORDERS"); do
    if [ "$i" -le "$FLAKY" ]; then customer="flaky-$i"; elif [ "$i" -eq "$ORDERS" ]; then customer="poison"; else customer="customer-$i"; fi
    curl -sf -o /dev/null -X POST "$API/api/orders" -H "Content-Type: application/json" \
      -d "{\"customer\":\"$customer\",\"amount\":10}"
  done
  # The duplicates repeat regular orders (ids FLAKY+1..), so each is a plain "charge twice?" question.
  for id in $(seq $((FLAKY + 1)) $((FLAKY + DUPLICATES))); do
    publish order.created "{\"eventId\":\"$(uuid)\",\"occurredAt\":\"$(date -u +%Y-%m-%dT%H:%M:%SZ)\",\"orderId\":$id,\"customer\":\"customer-$id\",\"amount\":10}"
  done
  publish order.created '{not json'
}

# Done when every non-DLQ queue is empty (nothing ready, waiting to retry or being processed) for 5 s.
settle() {
  local quiet=0
  for _ in $(seq 1 600); do
    if dc exec -T rabbitmq rabbitmqctl -q list_queues name messages |
      awk 'NR > 1 && $1 !~ /\.dlq$/ && $2 != 0 { busy = 1 } END { exit busy }'; then
      quiet=$((quiet + 1))
      [ "$quiet" -ge 5 ] && return
    else
      quiet=0
    fi
    sleep 1
  done
  echo "error: the queues did not drain" >&2
  exit 1
}

measure() { # prefix
  local p="$1" t0 rows distinct
  start
  t0="$(now_ms)"
  send_input
  settle
  r[$p.time]="$(seconds $(($(now_ms) - t0 - 5000)))"
  read -r rows distinct <<<"$(sql 'select count(*), count(distinct order_id) from payments')"
  r[$p.rows]="$rows"
  r[$p.twice]="$((rows - distinct))"
  r[$p.duplicates]="$(count payment-worker 'duplicate ignored')"
  r[$p.retries]="$(count payment-worker 'will retry')"
  r[$p.flaky]="$(dc logs --no-log-prefix payment-worker 2>/dev/null | grep -c 'paid order .* (flaky-' || true)"
  r[$p.dlq]="$(queue payment.order-created.dlq)"
  r[$p.notified]="$(count notification-worker 'notified')"
  r[$p.notification_dlq]="$(queue notification.order-created.dlq)"
  # Every message that reached payment.order-created ends as a payment, an ignored duplicate or a
  # message in the DLQ; whatever is left was lost.
  local dlq="${r[$p.dlq]}"
  [ "$dlq" = "-" ] && dlq=0
  r[$p.lost]="$((ORDERS + DUPLICATES + 1 - rows - ${r[$p.duplicates]} - dlq))"
  dc down >/dev/null 2>&1
}

declare -A r
cleanup() { [ -n "${WORKTREE:-}" ] && git worktree remove --force "$WORKTREE" >/dev/null 2>&1 || true; }
trap cleanup EXIT

if [ -n "$BEFORE" ]; then
  WORKTREE="$(mktemp -d)/dsl-$BEFORE"
  git worktree add --detach "$WORKTREE" "$BEFORE" >/dev/null 2>&1
  DIR="$WORKTREE" PROJECT="dsl-before" LABEL="$BEFORE"
  measure before
fi
DIR="$PWD" PROJECT="dsl-demo" LABEL="$(git rev-parse --short HEAD)"
measure after

col() { [ -n "$BEFORE" ] && printf ' %s |' "$1"; printf ' %s |\n' "$2"; }
{
  printf '| Input: %s orders, %s duplicated events, 1 malformed message |' "$ORDERS" "$DUPLICATES"
  col "$BEFORE" "this version"
  printf '| --- |'
  col "---" "---"
  printf '| Payments recorded |'
  col "${r[before.rows]:-}" "${r[after.rows]}"
  printf '| Orders charged twice |'
  col "${r[before.twice]:-}" "${r[after.twice]}"
  printf '| Duplicates recognized and ignored |'
  col "${r[before.duplicates]:-}" "${r[after.duplicates]}"
  printf '| Failed attempts sent to retry |'
  col "${r[before.retries]:-}" "${r[after.retries]}"
  printf '| Flaky orders charged after a retry (of %s) |' "$FLAKY"
  col "— (no simulated failures)" "${r[after.flaky]}"
  printf '| Messages parked in payment.order-created.dlq |'
  col "${r[before.dlq]:-}" "${r[after.dlq]}"
  printf '| Messages lost |'
  col "${r[before.lost]:-}" "${r[after.lost]}"
  printf '| Notifications sent (duplicates included: at-least-once) |'
  col "${r[before.notified]:-}" "${r[after.notified]}"
  printf '| Messages parked in notification.order-created.dlq |'
  col "${r[before.notification_dlq]:-}" "${r[after.notification_dlq]}"
  printf '| Time until every queue was empty |'
  col "${r[before.time]:-}" "${r[after.time]}"
  echo
  echo "Measured on $(date -u +%Y-%m-%dT%H:%MZ), commit \`$(git rev-parse --short HEAD)\`${BEFORE:+ against \`$BEFORE\`}."
  echo "Simulated work: payment 200 ms, email 50 ms, one replica each, one message at a time (prefetch 1)."
  echo "Retries: 3 attempts, 2 s apart. \"-\" = the queue does not exist in that version."
  echo
  echo "- Docker: $(docker version --format '{{.Server.Version}}') on $(docker info --format '{{.OperatingSystem}}, {{.NCPU}} CPUs')"
} | tee ${REPORT:+"$REPORT"}
