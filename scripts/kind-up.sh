#!/usr/bin/env bash
# Runs the whole platform on a local Kubernetes cluster (kind) and checks it end to end.
#
# Usage: scripts/kind-up.sh                (CLUSTER=dsl, PORT=18080, ORDERS=10 by default)
# Remove: kind delete cluster --name dsl
#
#   1. Creates the kind cluster (if missing), builds the images and loads them into it.
#   2. Applies k8s/ in dependency order (tier label): base -> backing -> platform -> app, waiting for
#      each tier to be ready, so no pod sits in restart back-off waiting for what it needs.
#   3. Sends ORDERS orders through the gateway (port-forward on PORT) and checks that each one reached
#      PostgreSQL (order-api), MySQL (payment-worker) and the notification-worker log, and shows how the
#      gateway spread them over the two order-api pods.
#
# Requires: Docker, kind, kubectl, curl.
set -euo pipefail

cd "$(git rev-parse --show-toplevel)"

CLUSTER="${CLUSTER:-dsl}"
PORT="${PORT:-18080}"
ORDERS="${ORDERS:-10}"
NS=dsl
SERVICES=(config-server discovery-server gateway order-api payment-worker notification-worker)
API="http://localhost:$PORT"

log() { echo ">> $*" >&2; }
k() { kubectl --context "kind-$CLUSTER" -n "$NS" "$@"; }
apply_tier() { kubectl --context "kind-$CLUSTER" apply -k k8s -l "tier=$1" >/dev/null; }

if ! kind get clusters 2>/dev/null | grep -qx "$CLUSTER"; then
  log "creating kind cluster $CLUSTER"
  kind create cluster --name "$CLUSTER" --wait 120s
fi
# Make sure kubectl can reach it even if its kubeconfig entry was removed (e.g. by a failed kind delete).
kind export kubeconfig --name "$CLUSTER" >/dev/null 2>&1

log "building and loading images"
images=()
for s in "${SERVICES[@]}"; do
  docker build -q -t "dsl/$s:local" "$s" >/dev/null
  images+=("dsl/$s:local")
done
kind load docker-image --name "$CLUSTER" "${images[@]}" >/dev/null

# Second run: the deployments already exist and keep their pods, which run the previous build.
rerun=$(k get deployment order-api -o name 2>/dev/null || true)

log "applying tier base"
apply_tier base
# The broker topology is the same rabbitmq/ files docker compose mounts (see k8s/kustomization.yaml).
k create configmap rabbitmq-definitions \
  --from-file=rabbitmq/rabbitmq.conf --from-file=rabbitmq/definitions.json \
  --dry-run=client -o yaml | k apply -f - >/dev/null

for tier in backing platform app; do
  log "applying tier $tier"
  apply_tier "$tier"
  # Controllers create the pods a moment after apply: wait until they exist before waiting on them.
  for _ in $(seq 1 30); do
    [ -n "$(k get pod -l "tier=$tier" -o name 2>/dev/null)" ] && break
    sleep 1
  done
  k wait --for=condition=Ready pod -l "tier=$tier" --timeout=300s >/dev/null
done

if [ -n "$rerun" ]; then
  log "restarting deployments to run the new images"
  k rollout restart deployment >/dev/null
fi
for s in "${SERVICES[@]}"; do k rollout status "deployment/$s" --timeout=300s >/dev/null; done

log "port-forward gateway -> $API"
k port-forward svc/gateway "$PORT:8080" >/dev/null 2>&1 &
pf=$!
trap 'kill $pf 2>/dev/null || true' EXIT

# Ready pods take a few seconds to appear in the registry: wait until the gateway routes to order-api.
for _ in $(seq 1 60); do
  [ "$(curl -s -m 3 -o /dev/null -w '%{http_code}' "$API/api/orders")" = 200 ] && break
  sleep 2
done

sql_orders() { k exec statefulset/postgres -- psql -U lab -d orders -tAc "$1"; }
sql_payments() { k exec statefulset/mysql -- sh -c "mysql -N -u\"\$MYSQL_USER\" -p\"\$MYSQL_PASSWORD\" payments -e '$1' 2>/dev/null"; }
count_logs() { k logs "deployment/$1" --tail=-1 2>/dev/null | grep -c "$2" || true; }

orders_before=$(sql_orders "select count(*) from orders")
payments_before=$(sql_payments "select count(*) from payments")
notified_before=$(count_logs notification-worker "notified ")

log "creating $ORDERS orders through the gateway"
for i in $(seq 1 "$ORDERS"); do
  curl -sf -m 10 -o /dev/null -X POST "$API/api/orders" -H "Content-Type: application/json" \
    -d "{\"customer\":\"k8s-$i\",\"amount\":10}"
done

expected_orders=$((orders_before + ORDERS))
expected_payments=$((payments_before + ORDERS))
for _ in $(seq 1 60); do
  [ "$(sql_payments "select count(*) from payments")" -ge "$expected_payments" ] &&
    [ "$(($(count_logs notification-worker "notified ") - notified_before))" -ge "$ORDERS" ] && break
  sleep 1
done

orders=$(sql_orders "select count(*) from orders")
payments=$(sql_payments "select count(*) from payments")
notified=$(($(count_logs notification-worker "notified ") - notified_before))
# order-api logs one line per published order: count them per pod to see the gateway's load balancing.
per_pod=$(for p in $(k get pod -l app=order-api -o name); do
  echo "${p#pod/}=$(k logs "$p" --tail=-1 | grep -c 'published OrderCreated' || true)"
done | tr '\n' ' ')

echo
echo "orders in PostgreSQL:     $orders (expected $expected_orders)"
echo "payments in MySQL:        $payments (expected $expected_payments)"
echo "notifications sent:       $notified (expected $ORDERS)"
echo "orders per order-api pod: $per_pod"
echo
k get pods --no-headers | awk '{ print "  " $1, $2, $3, "restarts=" $4 }'

[ "$orders" -eq "$expected_orders" ] && [ "$payments" -eq "$expected_payments" ] && [ "$notified" -eq "$ORDERS" ]
