-- What the server tells a refused or curious caller: no landmark, no secret, nothing extra.
-- Test helpers. They live in pg_temp, so they exist only for this test's session and never touch the schema.
create function pg_temp.fail(label text, got text, want text) returns void language plpgsql as $$
begin raise exception 'FAIL %: got [%], want [%]', label, got, want; end $$;

create function pg_temp.expect(label text, got text, want text) returns void language plpgsql as $$
begin if got is distinct from want then perform pg_temp.fail(label, got, want); end if; end $$;

-- Runs a statement and checks that it fails with the given SQLSTATE.
create function pg_temp.expect_err(label text, stmt text, want_state text) returns void language plpgsql as $$
declare s text;
begin
  begin
    execute stmt;
  exception when others then
    get stacked diagnostics s = returned_sqlstate;
    if s <> want_state then perform pg_temp.fail(label, s, want_state); end if;
    return;
  end;
  perform pg_temp.fail(label, 'no error', want_state);
end $$;

create function pg_temp.mkuser(n text, adm boolean default false) returns uuid language plpgsql as $$
declare u uuid;
begin
  insert into auth.users (email) values (n || '@test.invalid') returning id into u;
  if adm then update public.profiles set is_admin = true where id = u; end if;
  return u;
end $$;

-- Pretends the next calls come from this user (what Supabase does with the sign-in token).
create function pg_temp.as_user(u uuid) returns void language sql as $$
  select set_config('request.jwt.claim.sub', coalesce(u::text, ''), true) $$;

-- Independent signature code for the tests: first 16 bytes of HMAC-SHA256, base64url, no padding.
create function pg_temp.sign(secret bytea, t text) returns text language sql as $$
  select translate(rtrim(encode(substring(hmac(convert_to(t, 'UTF8'), secret, 'sha256') from 1 for 16), 'base64'), '='), '+/', '-_') $$;

create function pg_temp.secret_of(s uuid) returns bytea language sql as $$ select digest(s::text, 'sha256') $$;

-- A station whose secret the test can recompute: sha256 of its id.
create function pg_temp.mkstation(lid text, printed boolean default false) returns uuid language plpgsql as $$
declare id uuid := gen_random_uuid();
begin
  insert into public.stations (id, landmark_id, printed, secret, paired_at)
  values (id, lid, printed, pg_temp.secret_of(id), now());
  return id;
end $$;

create function pg_temp.win() returns bigint language sql as $$ select floor(extract(epoch from now()) / 15)::bigint $$;

create function pg_temp.code(s uuid, w bigint) returns text language sql as $$
  select 'LKB1.' || s || '.' || w || '.' || pg_temp.sign(pg_temp.secret_of(s), 'LKB1.' || s || '.' || w) $$;

create function pg_temp.pcode(s uuid) returns text language sql as $$
  select 'LKP1.' || s || '.' || pg_temp.sign(pg_temp.secret_of(s), 'LKP1.' || s) $$;

-- Latitude of a point north_m metres due north of the landmark, and the landmark's longitude.
create function pg_temp.lat(lid text, north_m double precision default 0) returns double precision language sql as $$
  select l.lat + degrees(north_m / 6371000.0) from public.landmarks l where l.id = lid $$;
create function pg_temp.lng(lid text) returns double precision language sql as $$
  select l.lng from public.landmarks l where l.id = lid $$;

-- One scan by a user. Returns just the status text.
create function pg_temp.claim(u uuid, payload text, lat double precision, lng double precision,
                              acc double precision default 5, mocked boolean default false)
returns text language plpgsql as $$
begin
  perform pg_temp.as_user(u);
  return (public.claim_medal(payload, lat, lng, acc, mocked)) ->> 'status';
end $$;

-- A good scan from 10 m away with good accuracy.
create function pg_temp.good(u uuid, payload text, lid text) returns text language sql as $$
  select pg_temp.claim(u, payload, pg_temp.lat(lid, 10), pg_temp.lng(lid)) $$;

do $$
declare
  admin uuid := pg_temp.mkuser('admin', true); s uuid := pg_temp.mkstation('sky-ranch'); w bigint := pg_temp.win(); r jsonb; u uuid; c record; n int := 0;
  lat0 double precision := pg_temp.lat('sky-ranch', 10); lng0 double precision := pg_temp.lng('sky-ranch');
  far double precision := pg_temp.lat('sky-ranch', 9000);
begin
  update public.landmarks set enabled = false where id = 'corregidor';
  -- Every refusal answers with the status and nothing else (in particular no landmark name or id).
  for c in select * from (values
      ('invalid', 'garbage', lat0, 5.0, false, pg_temp.code(s, w)),
      ('expired', null, lat0, 5.0, false, pg_temp.code(s, w - 50)),
      ('closed', null, lat0, 5.0, false, pg_temp.code(pg_temp.mkstation('corregidor'), w)),
      ('no_location', null, null, 5.0, false, pg_temp.code(s, w)),
      ('mock_location', null, lat0, 5.0, true, pg_temp.code(s, w)),
      ('weak_location', null, lat0, 500.0, false, pg_temp.code(s, w)),
      ('too_far', null, far, 5.0, false, pg_temp.code(s, w))
    ) v(want, junk, la, acc, mocked, payload)
  loop
    n := n + 1;
    u := pg_temp.mkuser('ref' || n);
    perform pg_temp.as_user(u);
    r := public.claim_medal(coalesce(c.junk, c.payload), c.la, case when c.la is null then null else lng0 end, c.acc, c.mocked);
    perform pg_temp.expect('refusal status ' || c.want, r ->> 'status', c.want);
    perform pg_temp.expect('refusal ' || c.want || ' carries only the status', (select string_agg(k, ',') from jsonb_object_keys(r) k), 'status');
  end loop;
  -- Only a success and "you already have it" name the landmark.
  u := pg_temp.mkuser('names');
  perform pg_temp.as_user(u);
  r := public.claim_medal(pg_temp.code(s, w), lat0, lng0, 5, false);
  perform pg_temp.expect('awarded keys', (select string_agg(k, ',' order by k) from jsonb_object_keys(r) k), 'landmark_id,status');
  r := public.claim_medal(pg_temp.code(s, w), lat0, lng0, 5, false);
  perform pg_temp.expect('already_earned keys', (select string_agg(k, ',' order by k) from jsonb_object_keys(r) k), 'landmark_id,status');
  r := public.claim_medal(pg_temp.code(s, w - 50), lat0, lng0, 5, false);
  perform pg_temp.expect('a holder who scans an expired code is told already_earned, nothing about the code', r ->> 'status', 'already_earned');

  -- No response ever carries a station secret.
  perform pg_temp.as_user(admin);
  perform pg_temp.expect('printed station response has no secret key', (public.create_station('sky-ranch', true) ? 'secret')::text || (public.create_station('sky-ranch', true) ? 'secret_hex')::text, 'falsefalse');
  r := public.create_station('sky-ranch', false);
  perform pg_temp.expect('tablet station response keys', (select string_agg(k, ',' order by k) from jsonb_object_keys(r) k), 'landmark_id,pairing_code,pairing_expires_at,station_id');
  perform pg_temp.expect('tablet station response has no secret', (r::text ~* 'secret')::text, 'false');
  perform pg_temp.expect('catalogue for an admin has no secret', (public.catalogue()::text ~* 'secret')::text, 'false');
  perform pg_temp.expect('profile has no secret', (public.my_profile()::text ~* 'secret')::text, 'false');
  perform pg_temp.expect('switch responses are small', (select string_agg(k, ',' order by k) from jsonb_object_keys(public.set_landmark_enabled('sky-ranch', true)) k), 'enabled,id');
  perform pg_temp.expect('region switch response is small', (select string_agg(k, ',' order by k) from jsonb_object_keys(public.set_region_enabled('cavite', true)) k), 'enabled,id');
  perform pg_temp.expect('a null region switch turns it off, never on', public.set_region_enabled('cavite', null) ->> 'enabled', 'false');
  perform pg_temp.expect('...and is stored as off', (select enabled::text from public.regions where id = 'cavite'), 'false');
  perform public.set_region_enabled('cavite', true);
  perform public.set_landmark_enabled('sky-ranch', null);
  perform pg_temp.expect('a null landmark switch is stored as off', (select enabled::text from public.landmarks where id = 'sky-ranch'), 'false');
  perform public.set_landmark_enabled('sky-ranch', true);
  -- pair_station hands the secret over exactly once and only to someone holding the code.
  r := public.create_station('balite-falls', false);
  perform pg_temp.as_user(null);
  perform pg_temp.expect('a failed pairing leaks nothing', (select string_agg(k, ',' order by k) from jsonb_object_keys(public.pair_station('NOPE-NOPE')) k), 'error,ok');
end $$;

-- The pairing throttle counts the last minute, not the last second or the last hour.
do $$
declare admin uuid := pg_temp.mkuser('admin2', true); r jsonb; code text; n int;
begin
  perform pg_temp.as_user(admin);
  r := public.create_station('sky-ranch', false);
  code := r ->> 'pairing_code';
  perform pg_temp.as_user(null);
  delete from public.pairing_attempts;
  insert into public.pairing_attempts (created_at) select now() - interval '45 seconds' from generate_series(1, 30);
  perform pg_temp.expect('30 tries 45 seconds ago still count', public.pair_station(code) ->> 'error', 'too_many_attempts');
  update public.pairing_attempts set created_at = now() - interval '61 seconds';
  perform pg_temp.expect('30 tries 61 seconds ago no longer count', public.pair_station(code) ->> 'ok', 'true');
  delete from public.pairing_attempts;
  insert into public.pairing_attempts (created_at) select now() from generate_series(1, 29);
  perform pg_temp.as_user(admin);
  r := public.create_station('sky-ranch', false);
  perform pg_temp.as_user(null);
  perform pg_temp.expect('29 tries in the last minute: still allowed', public.pair_station(r ->> 'pairing_code') ->> 'ok', 'true');
end $$;
