-- Claim basics: the section 6 test vector, awarded, logging, and the helper maths against the Kotlin reference values.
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
  vec_secret bytea := decode('00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff', 'hex');
  vec_station uuid := '11111111-2222-3333-4444-555555555555';
  u uuid := pg_temp.mkuser('vector');
  s uuid; r jsonb; k int; secret bytea; st text; w bigint;
begin
  -- Section 6 test vector: the production signer reproduces both codes.
  perform pg_temp.expect('vector changing signature', public.lakbay_sign(vec_secret, 'LKB1.11111111-2222-3333-4444-555555555555.119333333'), 'NdegPtWFrXfE1TyLsmSQpQ');
  perform pg_temp.expect('vector printed signature', public.lakbay_sign(vec_secret, 'LKP1.11111111-2222-3333-4444-555555555555'), 'oEbw0oFVUmjUJThPlT3UOQ');
  perform pg_temp.expect('vector window', public.lakbay_window(to_timestamp(1790000000000 / 1000.0))::text, '119333333');

  -- ...and claim_medal accepts the printed vector code end to end (a printed code does not depend on the clock).
  insert into public.stations (id, landmark_id, printed, secret, paired_at) values (vec_station, 'aguinaldo-shrine', true, vec_secret, now());
  perform pg_temp.expect('printed vector code is accepted', pg_temp.good(u, 'LKP1.11111111-2222-3333-4444-555555555555.oEbw0oFVUmjUJThPlT3UOQ', 'aguinaldo-shrine'), 'awarded');
  -- The changing vector code has a valid signature but a window from the past: "expired", not "invalid".
  perform pg_temp.expect('changing vector code: right signature, old window',
    pg_temp.good(pg_temp.mkuser('vector2'), 'LKB1.11111111-2222-3333-4444-555555555555.119333333.NdegPtWFrXfE1TyLsmSQpQ', 'aguinaldo-shrine'), 'invalid');
  -- (aguinaldo's vector station is a printed sign, so a changing code from it is refused as invalid; a tablet station below shows "expired".)
  insert into public.stations (id, landmark_id, printed, secret, paired_at) values ('0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d', 'sky-ranch', false, vec_secret, now());
  perform pg_temp.expect('vector secret on a tablet: signature good, window old -> expired',
    pg_temp.good(pg_temp.mkuser('vector3'), 'LKB1.0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d.119333333.' || public.lakbay_sign(vec_secret, 'LKB1.0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d.119333333'), 'sky-ranch'), 'expired');

  -- Five more signatures, computed independently with Python (same vectors as the Kotlin tests).
  for k, st, w, secret in
    select v.k, v.st, v.w, (select decode(string_agg(lpad(to_hex((i * (v.k + 3) + v.k) & 255), 2, '0'), '' order by i), 'hex') from generate_series(0, 31) i)
      from (values (1, '11111111-2222-3333-4444-555555555555', 119333333::bigint), (2, '0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d', 66666666), (3, 'ffffffff-ffff-4fff-bfff-ffffffffffff', 133333333),
                   (4, '00000000-0000-0000-0000-000000000000', 119333334), (5, '9d1c2b3a-aaaa-bbbb-cccc-123456789abc', 0)) v(k, st, w)
  loop
    perform pg_temp.expect('python vector ' || k, public.lakbay_sign(secret, 'LKB1.' || st || '.' || w),
      (array['_CTVf5Lhju-xRvxb8_pRZw', 'OIhal0Yx86rRGOBK4oZT9A', 'ES5TGymx8HeMUzxTh2yLgQ', 'TrijCgTG-KkiF-LHr9D-FQ', '0K1f9LAr8yac59_5FmOV3g'])[k]);
    perform pg_temp.expect('python printed vector ' || k, public.lakbay_sign(secret, 'LKP1.' || st),
      (array['RG_9v8CVcI0j9BtWaFRczA', 'q83b2ysB9zd1vIJyHncGNg', 'Mg77KQkteX-68klk8Hw1Tg', '3x9DCP-Z5YxZa6N4T4CPqA', 'V-nrR7-NT7La_eyCg7HgsQ'])[k]);
  end loop;

  -- Window maths: floor division, also before 1970.
  perform pg_temp.expect('window at 0', public.lakbay_window(to_timestamp(0))::text, '0');
  perform pg_temp.expect('window at 14.999 s', public.lakbay_window(to_timestamp(14.999))::text, '0');
  perform pg_temp.expect('window at 15 s', public.lakbay_window(to_timestamp(15))::text, '1');
  perform pg_temp.expect('window at -1 ms rounds down', public.lakbay_window(to_timestamp(-0.001))::text, '-1');
  perform pg_temp.expect('window at -15.001 s', public.lakbay_window(to_timestamp(-15.001))::text, '-2');

  -- Distance maths against the same reference values as the Kotlin tests (Python haversine, R = 6371000 m).
  perform pg_temp.expect('1 degree of latitude', round(public.lakbay_distance_m(0, 0, 1, 0)::numeric, 3)::text, '111194.927');
  perform pg_temp.expect('antimeridian', round(public.lakbay_distance_m(0, 179.9, 0, -179.9)::numeric, 3)::text, '22238.985');
  perform pg_temp.expect('Manila to Aguinaldo', round(public.lakbay_distance_m(14.5995, 120.9842, 14.4451, 120.9070)::numeric, 3)::text, '19073.884');
  perform pg_temp.expect('Corregidor to Aguinaldo', round(public.lakbay_distance_m(14.3882, 120.5906, 14.4451, 120.9070)::numeric, 3)::text, '34656.645');
  perform pg_temp.expect('same point', public.lakbay_distance_m(14.4, 120.9, 14.4, 120.9)::text, '0');
  perform pg_temp.expect('antipode is finite', (public.lakbay_distance_m(84.19606369634172, -177.79781438432593, -84.19606369634172, 2.2021856156740682) between 20015000 and 20015200)::text, 'true');
end $$;

-- Awarded: the medal is stored once, the try is logged with status and distance, and nothing else about the phone.
do $$
declare u uuid := pg_temp.mkuser('winner'); s uuid := pg_temp.mkstation('sky-ranch'); r jsonb; d double precision;
begin
  perform pg_temp.as_user(u);
  r := public.claim_medal(pg_temp.code(s, pg_temp.win()), pg_temp.lat('sky-ranch', 10), pg_temp.lng('sky-ranch'), 5, false);
  perform pg_temp.expect('awarded status', r ->> 'status', 'awarded');
  perform pg_temp.expect('awarded names the landmark', r ->> 'landmark_id', 'sky-ranch');
  perform pg_temp.expect('medal stored', (select count(*) from public.claims where user_id = u and landmark_id = 'sky-ranch' and station_id = s)::text, '1');
  d := (select distance_m from public.claims where user_id = u);
  perform pg_temp.expect('stored distance is about 10 m', (abs(d - 10) < 0.01)::text, 'true');
  perform pg_temp.expect('attempt logged', (select status || ':' || (station_id = s) || ':' || (abs(distance_m - 10) < 0.01) from public.claim_attempts where user_id = u), 'awarded:true:true');
  perform pg_temp.expect('exactly one log row', (select count(*) from public.claim_attempts where user_id = u)::text, '1');

  -- every window from -1 to 2 behind is accepted, in a fresh account each time
  perform pg_temp.expect('window one ahead is accepted', pg_temp.good(pg_temp.mkuser('w-1'), pg_temp.code(s, pg_temp.win() + 1), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('window now is accepted', pg_temp.good(pg_temp.mkuser('w0'), pg_temp.code(s, pg_temp.win()), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('window one behind is accepted', pg_temp.good(pg_temp.mkuser('w1'), pg_temp.code(s, pg_temp.win() - 1), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('window two behind is accepted', pg_temp.good(pg_temp.mkuser('w2'), pg_temp.code(s, pg_temp.win() - 2), 'sky-ranch'), 'awarded');
  -- a printed sign works too, and any time
  perform pg_temp.expect('printed sign works', pg_temp.good(pg_temp.mkuser('p1'), pg_temp.pcode(pg_temp.mkstation('sky-ranch', true)), 'sky-ranch'), 'awarded');
end $$;
