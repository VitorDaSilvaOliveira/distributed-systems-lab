#!/usr/bin/env bash
# Step #2: shows the difference between a queue and pub/sub on the running platform and prints a
# Markdown report.
#
# Usage: scripts/demo-messaging.sh [REPORT.md]        (ORDERS=100 by default)
#
#   1. One replica of each worker: both services receive every order (pub/sub).
#   2. Two payment-worker replicas: they split the orders and none is charged twice (queue).
#   3. notification-worker stopped: orders keep being created and charged; notifications wait in
#      their queue and are delivered when it comes back.
#
# Each scenario starts the platform from scratch with docker compose, so counts start at zero.
# Requires: Docker with Compose, curl.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

ORDERS="${ORDERS:-100}"
REPORT="${1:-}"
API="http://localhost:8080"

log() { echo ">> $*" >&2; }
now_ms() { date +%s%3N; }
seconds() { awk -v ms="$1" 'BEGIN { printf "%.1f s", ms / 1000 }'; }

# Messages waiting in a queue, straight from the broker (no management statistics delay).
queue() { docker compose exec -T rabbitmq rabbitmqctl -q list_queues name "$2" | awk -v q="$1" '$1 == q { print $2 }'; }
# Log lines of a service (all its replicas) matching a pattern.
count() { docker compose logs --no-log-prefix "$1" 2>/dev/null | grep -c "$2" || true; }

start() {
  log "starting the platform ($*)"
  docker compose down >/dev/null 2>&1
  docker compose up -d --no-build "$@" >/dev/null 2>&1
  for _ in $(seq 1 90); do
    # The gateway answers 200 on /api/orders only once order-api is up and in the registry.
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

create_orders() {
  log "creating $ORDERS orders"
  for i in $(seq 1 "$ORDERS"); do
    curl -sf -o /dev/null -X POST "$API/api/orders" -H "Content-Type: application/json" \
      -d "{\"customer\":\"customer-$i\",\"amount\":10}"
  done
}

wait_for() { # service pattern expected
  for _ in $(seq 1 600); do
    [ "$(count "$1" "$2")" -ge "$3" ] && return
    sleep 0.2
  done
  echo "error: $1 did not reach $3 \"$2\"" >&2
  exit 1
}

charged_twice() { docker compose logs --no-log-prefix payment-worker | grep -oE "paid order [0-9]+" | sort | uniq -d | wc -l | tr -d ' '; }
per_replica() {
  for c in $(docker compose ps -q payment-worker); do docker logs "$c" 2>&1 | grep -c "paid order" || true; done |
    paste -sd '+' | sed 's/+/ + /g'
}

declare -A r

log "building images"
docker compose build >/dev/null

# 1. One replica of each worker.
start
t0="$(now_ms)"
create_orders
wait_for payment-worker "paid order" "$ORDERS"
r[1.time]="$(seconds $(($(now_ms) - t0)))"
wait_for notification-worker "notified" "$ORDERS"
r[1.paid]="$(count payment-worker "paid order")"
r[1.twice]="$(charged_twice)"
r[1.notified]="$(count notification-worker "notified")"

# 2. Two payment-worker replicas share the payment queue.
start --scale payment-worker=2
t0="$(now_ms)"
create_orders
wait_for payment-worker "paid order" "$ORDERS"
r[2.time]="$(seconds $(($(now_ms) - t0)))"
wait_for notification-worker "notified" "$ORDERS"
r[2.paid]="$(count payment-worker "paid order") ($(per_replica))"
r[2.twice]="$(charged_twice)"
r[2.notified]="$(count notification-worker "notified")"

# 3. notification-worker is down while orders arrive.
start
log "stopping notification-worker"
docker compose stop notification-worker >/dev/null 2>&1
t0="$(now_ms)"
create_orders
wait_for payment-worker "paid order" "$ORDERS"
r[3.time]="$(seconds $(($(now_ms) - t0)))"
r[3.paid]="$(count payment-worker "paid order")"
r[3.twice]="$(charged_twice)"
r[3.waiting]="$(queue notification.order-created messages)"
log "starting notification-worker again"
t0="$(now_ms)"
docker compose start notification-worker >/dev/null 2>&1
wait_for notification-worker "notified" "$ORDERS"
r[3.catchup]="$(seconds $(($(now_ms) - t0)))"
r[3.notified]="$(count notification-worker "notified")"

docker compose down >/dev/null 2>&1

{
  echo "| | 1. One replica of each | 2. Two payment-worker replicas | 3. notification-worker down |"
  echo "| --- | --- | --- | --- |"
  echo "| Orders created | $ORDERS | $ORDERS | $ORDERS |"
  echo "| Charged by payment-worker | ${r[1.paid]} | ${r[2.paid]} | ${r[3.paid]} |"
  echo "| Charged twice | ${r[1.twice]} | ${r[2.twice]} | ${r[3.twice]} |"
  echo "| Time to charge every order | ${r[1.time]} | ${r[2.time]} | ${r[3.time]} |"
  echo "| Notified by notification-worker | ${r[1.notified]} | ${r[2.notified]} | ${r[3.notified]} (after restart) |"
  echo "| Waiting in notification.order-created while it was down | — | — | ${r[3.waiting]} |"
  echo "| Time to catch up after restart | — | — | ${r[3.catchup]} |"
  echo
  echo "Measured on $(date -u +%Y-%m-%dT%H:%MZ), commit \`$(git rev-parse --short HEAD)\`, $ORDERS orders."
  echo "Simulated work: payment 200 ms, email 50 ms, one message at a time per replica (prefetch 1)."
  echo
  echo "- Docker: $(docker version --format '{{.Server.Version}}') on $(docker info --format '{{.OperatingSystem}}, {{.NCPU}} CPUs')"
} | tee ${REPORT:+"$REPORT"}
