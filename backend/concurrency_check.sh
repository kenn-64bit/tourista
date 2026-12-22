#!/usr/bin/env bash
# Runs many scans and pairings AT THE SAME TIME against a throwaway Postgres, to check the locks in claim_medal
# and pair_station. The SQL tests in backend/tests use one session, so they cannot test this.
# Needs Docker and the Postgres image pinned in tools/verify/config.json.
#   backend/concurrency_check.sh                 checks the real SQL (all checks must pass)
#   backend/concurrency_check.sh --without-lock  removes the per-user lock first, to show the check can fail
#   backend/concurrency_check.sh --without-pair-locks  removes both pairing locks first (same purpose)
set -uo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
IMG=$(python3 -c "import json;print(json.load(open('$ROOT/tools/verify/config.json'))['postgres_image'])")
NAME=lakbay-race-$$
WORK=$(mktemp -d)
trap 'docker rm -f $NAME >/dev/null 2>&1; rm -rf "$WORK"' EXIT
docker run -d --rm --name $NAME --network none -e POSTGRES_PASSWORD=x --tmpfs /var/lib/postgresql/data:rw "$IMG" >/dev/null
for _ in $(seq 1 90); do [ "$(docker logs $NAME 2>&1 | grep -c 'ready to accept connections')" -ge 2 ] && break; sleep 1; done
psql_() { docker exec -i $NAME psql -X -q -At -v ON_ERROR_STOP=1 -U postgres -d postgres "$@"; }
psql_ -f - < "$ROOT/tools/verify/sql/supabase_shim.sql"
for f in "$ROOT"/backend/migrations/*.sql; do
  if [ "${1:-}" = "--without-lock" ] && [[ "$f" == *0002_functions.sql ]]; then
    sed 's/perform pg_advisory_xact_lock(hashtextextended(v_uid::text, 0));/null;/' "$f" | psql_ -f - 2>/dev/null
  elif [ "${1:-}" = "--without-pair-locks" ] && [[ "$f" == *0002_functions.sql ]]; then
    sed -e "s/perform pg_advisory_xact_lock(hashtextextended('pair_station', 0));/null;/" -e 's/^   for update;/;/' "$f" | psql_ -f - 2>/dev/null
  else
    psql_ -f - < "$f" 2>/dev/null
  fi
done

# Starting gate: a controller session holds advisory lock 777 for a few seconds. Every worker connects first and
# blocks on it, so when the controller lets go they all run at the same moment.
gate_start() { docker exec -i $NAME psql -X -q -At -U postgres -d postgres -c "select pg_advisory_lock(777); select pg_sleep(${1:-4});" >/dev/null 2>&1 & GATE=$!; sleep 0.7; }
gate_wait() { wait; }
GATE_SQL="select pg_advisory_lock_shared(777) is null;"

fail=0
check() { if [ "$2" = "$3" ]; then echo "PASS  $1 ($2)"; else echo "FAIL  $1: got $2, want $3"; fail=1; fi; }

# A user, a printed station with a known secret, and a helper that scans as that user.
psql_ <<'SQL'
insert into auth.users (id, email) values
  ('aaaaaaaa-0000-4000-8000-000000000001', 'racer1@test.invalid'), ('aaaaaaaa-0000-4000-8000-000000000002', 'racer2@test.invalid');
insert into public.stations (id, landmark_id, printed, secret, paired_at)
values ('bbbbbbbb-0000-4000-8000-000000000001', 'sky-ranch', true, decode(repeat('ab', 32), 'hex'), now());
SQL
scan() {  # scan <user id> <payload expression>
  psql_ <<SQL | grep -E '^(awarded|rate_limited|invalid|already_earned|too_far)$'
$GATE_SQL
select set_config('request.jwt.claim.sub', '$1', false) is null;
select (public.claim_medal($2, l.lat, l.lng, 5, false)) ->> 'status' from public.landmarks l where l.id = 'sky-ranch';
SQL
}
GOOD="'LKP1.bbbbbbbb-0000-4000-8000-000000000001.' || public.lakbay_sign(decode(repeat('ab', 32), 'hex'), 'LKP1.bbbbbbbb-0000-4000-8000-000000000001')"

# 1. 25 identical scans at once by one user: exactly one medal.
gate_start 4
for i in $(seq 1 25); do scan aaaaaaaa-0000-4000-8000-000000000001 "$GOOD" > "$WORK/claim$i" & done; gate_wait
check "25 parallel scans: awarded" "$(cat "$WORK"/claim* | grep -c '^awarded$')" 1
check "25 parallel scans: already_earned" "$(cat "$WORK"/claim* | grep -c '^already_earned$')" 11
check "25 parallel scans: rate_limited after 12 tries" "$(cat "$WORK"/claim* | grep -c '^rate_limited$')" 13
check "25 parallel scans: medals stored" "$(psql_ -c "select count(*) from public.claims where user_id = 'aaaaaaaa-0000-4000-8000-000000000001'")" 1

# 2. 40 bad scans at once by one user: the rate limit lets exactly 12 through, and only those are logged.
gate_start 5
for i in $(seq 1 40); do scan aaaaaaaa-0000-4000-8000-000000000002 "'garbage $i'" > "$WORK/rate$i" & done; gate_wait
check "40 parallel bad scans: invalid" "$(cat "$WORK"/rate* | grep -c '^invalid$')" 12
check "40 parallel bad scans: rate_limited" "$(cat "$WORK"/rate* | grep -c '^rate_limited$')" 28
check "40 parallel bad scans: rows logged" "$(psql_ -c "select count(*) from public.claim_attempts where user_id = 'aaaaaaaa-0000-4000-8000-000000000002'")" 12

# 3. 15 tablets try the same pairing code at once: exactly one gets the secret.
psql_ -c "insert into public.stations (id, landmark_id, printed, secret, pairing_code_hash, pairing_expires_at)
          values ('bbbbbbbb-0000-4000-8000-000000000002', 'corregidor', false, decode(repeat('cd', 32), 'hex'),
                  encode(digest('RACECODE', 'sha256'), 'hex'), now() + interval '1 hour')"
gate_start 4
for i in $(seq 1 15); do psql_ -c "select pg_advisory_lock_shared(777) is null; select public.pair_station('RACE-CODE') ->> 'ok'" > "$WORK/pair$i" 2>&1 & done; gate_wait
check "15 parallel pairings: ok" "$(cat "$WORK"/pair* | grep -c '^true$')" 1
check "15 parallel pairings: refused" "$(cat "$WORK"/pair* | grep -c '^false$')" 14

[ $fail = 0 ] && echo "ALL CONCURRENCY CHECKS PASSED" || echo "CONCURRENCY CHECKS FAILED"
exit $fail
