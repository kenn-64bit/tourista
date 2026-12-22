-- Pairing a tablet: the code works once, in time, and only for the right station.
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
  admin uuid := pg_temp.mkuser('admin', true); r jsonb; code text; sid uuid; res jsonb; w bigint := pg_temp.win(); n int; secret bytea;
  visitor uuid := pg_temp.mkuser('visitor');
begin
  perform pg_temp.as_user(admin);
  r := public.create_station('sky-ranch', false);
  code := r ->> 'pairing_code';
  sid := (r ->> 'station_id')::uuid;
  secret := (select s.secret from public.stations s where s.id = sid);

  -- a wrong code is refused and counted
  perform pg_temp.as_user(null);
  perform pg_temp.expect('wrong code refused', public.pair_station('ZZZZ-ZZZZ') ->> 'error', 'invalid_pairing_code');
  perform pg_temp.expect('empty code refused', public.pair_station('') ->> 'error', 'invalid_pairing_code');
  perform pg_temp.expect('null code refused', public.pair_station(null) ->> 'error', 'invalid_pairing_code');
  perform pg_temp.expect('the unpaired station is still unpaired', (select (paired_at is null)::text from public.stations where id = sid), 'true');

  -- first use works and hands over the secret once
  res := public.pair_station(code);
  perform pg_temp.expect('pairing succeeds', res ->> 'ok', 'true');
  perform pg_temp.expect('it returns the secret', res ->> 'secret_hex', encode(secret, 'hex'));
  perform pg_temp.expect('it returns the station and landmark', (res ->> 'station_id') || ':' || (res ->> 'landmark_id') || ':' || (res ->> 'landmark_name'), sid || ':sky-ranch:Sky Ranch Tagaytay');
  perform pg_temp.expect('the station is now paired', (select (paired_at is not null)::text from public.stations where id = sid), 'true');
  perform pg_temp.expect('the code is wiped', (select (pairing_code_hash is null and pairing_expires_at is null)::text from public.stations where id = sid), 'true');

  -- second use refused, in every spelling
  perform pg_temp.expect('pairing code used twice: refused', public.pair_station(code) ->> 'ok', 'false');
  perform pg_temp.expect('...lower case', public.pair_station(lower(code)) ->> 'ok', 'false');
  perform pg_temp.expect('...without the dash', public.pair_station(replace(code, '-', '')) ->> 'ok', 'false');
  perform pg_temp.expect('the refusal does not say why', public.pair_station(code) ->> 'error', 'invalid_pairing_code');

  -- the secret the tablet received really signs codes the server accepts
  perform pg_temp.expect('a code signed with the returned secret is accepted',
    pg_temp.good(visitor, 'LKB1.' || sid || '.' || w || '.' || pg_temp.sign(decode(res ->> 'secret_hex', 'hex'), 'LKB1.' || sid || '.' || w), 'sky-ranch'), 'awarded');

  -- spelling: case, spaces and dashes do not matter when typing the code
  perform pg_temp.as_user(admin);
  r := public.create_station('corregidor', false);
  code := r ->> 'pairing_code';
  perform pg_temp.as_user(null);
  perform pg_temp.expect('typed in lower case with spaces', public.pair_station(' ' || lower(substr(code, 1, 4)) || '  ' || lower(substr(code, 6, 4)) || ' ') ->> 'ok', 'true');

  -- expired
  perform pg_temp.as_user(admin);
  r := public.create_station('corregidor', false);
  code := r ->> 'pairing_code';
  update public.stations set pairing_expires_at = now() - interval '1 second' where id = (r ->> 'station_id')::uuid;
  perform pg_temp.as_user(null);
  perform pg_temp.expect('expired code refused', public.pair_station(code) ->> 'ok', 'false');
  -- just inside the 24 hours
  perform pg_temp.as_user(admin);
  r := public.create_station('corregidor', false);
  code := r ->> 'pairing_code';
  update public.stations set pairing_expires_at = now() + interval '1 second' where id = (r ->> 'station_id')::uuid;
  perform pg_temp.as_user(null);
  perform pg_temp.expect('code with one second left works', public.pair_station(code) ->> 'ok', 'true');

  -- revoked before pairing
  perform pg_temp.as_user(admin);
  r := public.create_station('kaybiang-tunnel', false);
  code := r ->> 'pairing_code';
  perform public.revoke_stations('kaybiang-tunnel');
  perform pg_temp.as_user(null);
  perform pg_temp.expect('revoked station cannot be paired', public.pair_station(code) ->> 'ok', 'false');

  -- a printed sign has no pairing code at all
  perform pg_temp.as_user(admin);
  r := public.create_station('balite-falls', true);
  perform pg_temp.expect('printed station has no pairing code', (r ? 'pairing_code')::text, 'false');
  perform pg_temp.expect('printed station keeps no code hash', (select (pairing_code_hash is null)::text from public.stations where id = (r ->> 'station_id')::uuid), 'true');

  -- a one-time code from one station cannot pair another
  perform pg_temp.as_user(admin);
  r := public.create_station('peoples-park', false);
  declare c1 text := r ->> 'pairing_code'; r2 jsonb := public.create_station('peoples-park', false);
  begin
    perform pg_temp.as_user(null);
    res := public.pair_station(c1);
    perform pg_temp.expect('each code pairs its own station', res ->> 'station_id', r ->> 'station_id');
    perform pg_temp.expect('the other station is still unpaired', (select (paired_at is null)::text from public.stations where id = (r2 ->> 'station_id')::uuid), 'true');
  end;

  -- guessing is slowed down: 30 tries in a minute, then everything is refused until the minute passes
  delete from public.pairing_attempts;
  perform pg_temp.as_user(admin);
  r := public.create_station('sky-ranch', false);
  code := r ->> 'pairing_code';
  perform pg_temp.as_user(null);
  for n in 1..30 loop
    perform pg_temp.expect('guess ' || n, public.pair_station('GUES-S' || lpad(n::text, 3, '0')) ->> 'error', 'invalid_pairing_code');
  end loop;
  perform pg_temp.expect('31st try is throttled', public.pair_station('GUES-SXXX') ->> 'error', 'too_many_attempts');
  perform pg_temp.expect('even the right code is held back', public.pair_station(code) ->> 'error', 'too_many_attempts');
  update public.pairing_attempts set created_at = now() - interval '2 minutes';
  perform pg_temp.expect('after the minute the right code works', public.pair_station(code) ->> 'ok', 'true');
  update public.pairing_attempts set created_at = now() - interval '2 days';
  perform public.pair_station('CLEA-NUP1');
  perform pg_temp.expect('attempt rows older than a day are cleaned up',
    (select count(*) filter (where created_at < now() - interval '1 day') || ':' || count(*) from public.pairing_attempts), '0:1');

  -- the anonymous role may call it (a tablet has no account)
  perform pg_temp.as_user(admin);
  r := public.create_station('sky-ranch', false);
  code := r ->> 'pairing_code';
  set local role anon;
  res := public.pair_station(code);
  reset role;
  perform pg_temp.expect('a tablet with no account can pair', res ->> 'ok', 'true');
  perform pg_temp.expect('server_time is near the real time', (abs(public.server_time() - extract(epoch from clock_timestamp()) * 1000) < 5000)::text, 'true');
end $$;
