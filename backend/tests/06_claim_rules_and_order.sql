-- Every other claim result of spec section 7, the exact boundaries, and the order in which they apply.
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
  s uuid := pg_temp.mkstation('sky-ranch');
  s2 uuid := pg_temp.mkstation('sky-ranch');
  p uuid := pg_temp.mkstation('sky-ranch', true);
  w bigint := pg_temp.win();
  u uuid; n int := 0; c record; lat0 double precision := pg_temp.lat('sky-ranch', 10); lng0 double precision := pg_temp.lng('sky-ranch');
  r jsonb;
begin
  ----------------------------------------------------------------- already_earned
  u := pg_temp.mkuser('earned');
  perform pg_temp.expect('first scan', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('second scan, same code', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'already_earned');
  perform pg_temp.expect('second scan, another tablet at the landmark', pg_temp.good(u, pg_temp.code(s2, w), 'sky-ranch'), 'already_earned');
  perform pg_temp.expect('second scan, the printed sign', pg_temp.good(u, pg_temp.pcode(p), 'sky-ranch'), 'already_earned');
  perform pg_temp.as_user(u);
  r := public.claim_medal(pg_temp.code(s, w), lat0, lng0, 5, false);
  perform pg_temp.expect('already_earned names the landmark', r ->> 'landmark_id', 'sky-ranch');
  perform pg_temp.expect('still one medal', (select count(*) from public.claims where user_id = u)::text, '1');
  perform pg_temp.expect('already_earned is answered even from far away and with a mock location',
    pg_temp.claim(u, pg_temp.code(s, w), 14.5995, 120.9842, 5, true), 'already_earned');
  perform pg_temp.expect('another account can still earn it', pg_temp.good(pg_temp.mkuser('earned2'), pg_temp.code(s, w), 'sky-ranch'), 'awarded');

  ----------------------------------------------------------------- closed
  update public.landmarks set enabled = false where id = 'sky-ranch';
  perform pg_temp.expect('landmark off -> closed', pg_temp.good(pg_temp.mkuser('c1'), pg_temp.code(s, w), 'sky-ranch'), 'closed');
  perform pg_temp.expect('landmark off -> closed for a printed sign too', pg_temp.good(pg_temp.mkuser('c2'), pg_temp.pcode(p), 'sky-ranch'), 'closed');
  perform pg_temp.expect('a holder gets already_earned, not closed', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'already_earned');
  update public.landmarks set enabled = true where id = 'sky-ranch';
  update public.regions set enabled = false where id = 'cavite';
  perform pg_temp.expect('region off -> closed', pg_temp.good(pg_temp.mkuser('c3'), pg_temp.code(s, w), 'sky-ranch'), 'closed');
  update public.regions set enabled = true where id = 'cavite';
  perform pg_temp.expect('both on again -> awarded', pg_temp.good(pg_temp.mkuser('c4'), pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('closed is logged', (select count(*) from public.claim_attempts where status = 'closed')::text, '3');

  ----------------------------------------------------------------- expired (changing codes only)
  for c in select * from (values
      ('two windows ahead', 2, 'expired'), ('one window ahead', 1, 'awarded'), ('the current window', 0, 'awarded'),
      ('one window behind', -1, 'awarded'), ('two windows behind', -2, 'awarded'),
      ('three windows behind (about a minute old)', -3, 'expired'), ('a long time ago', -100000, 'expired')) v(label, off, want)
  loop
    n := n + 1;
    perform pg_temp.expect('age: ' || c.label, pg_temp.good(pg_temp.mkuser('age' || n), pg_temp.code(s, w + c.off), 'sky-ranch'), c.want);
  end loop;
  perform pg_temp.expect('age: window 0 (1970)', pg_temp.good(pg_temp.mkuser('age0'), pg_temp.code(s, 0), 'sky-ranch'), 'expired');
  perform pg_temp.expect('age: largest window that parses', pg_temp.good(pg_temp.mkuser('agemax'), pg_temp.code(s, 999999999999999), 'sky-ranch'), 'expired');
  perform pg_temp.expect('a printed sign never expires', pg_temp.good(pg_temp.mkuser('age-p'), pg_temp.pcode(p), 'sky-ranch'), 'awarded');

  ----------------------------------------------------------------- no_location
  n := 0;
  for c in select * from (values
      ('no latitude', null::double precision, 120.9::double precision), ('no longitude', 14.09, null), ('latitude 91', 91, 120.9),
      ('latitude -91', -91, 120.9), ('longitude 181', 14.09, 181), ('longitude -181', 14.09, -181),
      ('latitude NaN', 'NaN'::double precision, 120.9), ('longitude NaN', 14.09, 'NaN'),
      ('latitude infinity', 'Infinity'::double precision, 120.9), ('longitude -infinity', 14.09, '-Infinity')) v(label, la, lo)
  loop
    n := n + 1;
    perform pg_temp.expect('no_location: ' || c.label, pg_temp.claim(pg_temp.mkuser('nl' || n), pg_temp.code(s, w), c.la, c.lo), 'no_location');
  end loop;
  perform pg_temp.expect('no_location is logged with no distance',
    (select count(*) from public.claim_attempts where status = 'no_location' and distance_m is null)::text, '10');

  ----------------------------------------------------------------- mock_location
  perform pg_temp.expect('mocked = true', pg_temp.claim(pg_temp.mkuser('m1'), pg_temp.code(s, w), lat0, lng0, 5, true), 'mock_location');
  perform pg_temp.expect('mocked missing is treated as mocked', pg_temp.claim(pg_temp.mkuser('m2'), pg_temp.code(s, w), lat0, lng0, 5, null), 'mock_location');
  perform pg_temp.expect('mock_location still logs the distance',
    (select count(*) from public.claim_attempts where status = 'mock_location' and distance_m is not null)::text, '2');

  ----------------------------------------------------------------- weak_location
  n := 0;
  for c in select * from (values
      ('accuracy 150 is fine', 150::double precision, 'awarded'), ('accuracy 150.01', 150.01, 'weak_location'), ('accuracy 1000', 1000, 'weak_location'),
      ('accuracy missing', null, 'weak_location'), ('accuracy NaN', 'NaN', 'weak_location'), ('accuracy negative', -1, 'weak_location'),
      ('accuracy infinity', 'Infinity', 'weak_location'), ('accuracy 0', 0, 'awarded')) v(label, acc, want)
  loop
    n := n + 1;
    perform pg_temp.expect(c.label, pg_temp.claim(pg_temp.mkuser('wk' || n), pg_temp.code(s, w), lat0, lng0, c.acc, false), c.want);
  end loop;

  ----------------------------------------------------------------- too_far, boundaries (Sky Ranch radius is 300 m)
  n := 0;
  for c in select * from (values
      ('300 m away, accuracy 0: just inside', 299.99::double precision, 0::double precision, 'awarded'),
      ('300 m away, accuracy 0: just outside', 300.01, 0, 'too_far'),
      ('accuracy 10 allows 310 m', 309.99, 10, 'awarded'), ('accuracy 10 refuses 310.01 m', 310.01, 10, 'too_far'),
      ('accuracy 75 allows 375 m', 374.99, 75, 'awarded'), ('accuracy 75 refuses 375.01 m', 375.01, 75, 'too_far'),
      ('accuracy 100 is capped at 75: allows 374.99 m', 374.99, 100, 'awarded'), ('accuracy 100 is capped at 75: refuses 375.01 m', 375.01, 100, 'too_far'),
      ('accuracy 150 is capped at 75: refuses 380 m', 380, 150, 'too_far'),
      ('5 km away', 5000, 5, 'too_far')) v(label, metres, acc, want)
  loop
    n := n + 1;
    perform pg_temp.expect(c.label, pg_temp.claim(pg_temp.mkuser('tf' || n), pg_temp.code(s, w), pg_temp.lat('sky-ranch', c.metres), lng0, c.acc, false), c.want);
  end loop;
  perform pg_temp.expect('scan from Manila is too_far', pg_temp.claim(pg_temp.mkuser('manila'), pg_temp.code(s, w), 14.5995, 120.9842, 8, false), 'too_far');
  perform pg_temp.expect('too_far is logged with the real distance',
    (select (abs(distance_m - 5000) < 0.01)::text from public.claim_attempts where status = 'too_far' and distance_m between 4999 and 5001), 'true');
  -- Corregidor has a 3.5 km radius.
  perform pg_temp.expect('Corregidor, 3.4 km out, is accepted', pg_temp.claim(pg_temp.mkuser('corr1'), pg_temp.code(pg_temp.mkstation('corregidor'), w), pg_temp.lat('corregidor', 3400), pg_temp.lng('corregidor'), 5, false), 'awarded');
  perform pg_temp.expect('Corregidor, 3.6 km out, is too_far', pg_temp.claim(pg_temp.mkuser('corr2'), pg_temp.code(pg_temp.mkstation('corregidor'), w), pg_temp.lat('corregidor', 3600), pg_temp.lng('corregidor'), 5, false), 'too_far');
  perform pg_temp.expect('a landmark uses its own radius: Bonifacio 130 m is too_far', pg_temp.claim(pg_temp.mkuser('bon'), pg_temp.code(pg_temp.mkstation('bonifacio-trial-house'), w), pg_temp.lat('bonifacio-trial-house', 130), pg_temp.lng('bonifacio-trial-house'), 5, false), 'too_far');
end $$;

-- The order of spec section 7: the first rule that matches wins. Each case breaks two rules and expects the earlier one.
do $$
declare
  s uuid := pg_temp.mkstation('sky-ranch'); p uuid := pg_temp.mkstation('sky-ranch', true); w bigint := pg_temp.win();
  holder uuid := pg_temp.mkuser('holder'); u uuid; i int; n int := 0;
  lat0 double precision := pg_temp.lat('sky-ranch', 10); lng0 double precision := pg_temp.lng('sky-ranch');
  far double precision := pg_temp.lat('sky-ranch', 9000); bad text;
begin
  perform pg_temp.expect('setup: holder earns', pg_temp.good(holder, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  bad := 'LKB1.' || s || '.' || w || '.AAAAAAAAAAAAAAAAAAAAAA';

  -- 1. rate_limited beats everything (12 tries already in the last minute), and is not logged.
  u := pg_temp.mkuser('limited');
  insert into public.claim_attempts (user_id, status) select u, 'invalid' from generate_series(1, 12);
  perform pg_temp.expect('rate_limited beats invalid', pg_temp.good(u, bad, 'sky-ranch'), 'rate_limited');
  perform pg_temp.expect('rate_limited beats a good code', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'rate_limited');
  perform pg_temp.expect('rate_limited is not logged', (select count(*) from public.claim_attempts where user_id = u)::text, '12');
  perform pg_temp.expect('rate_limited gives no landmark', (public.claim_medal(pg_temp.code(s, w), lat0, lng0, 5, false)) ->> 'landmark_id', null);
  u := pg_temp.mkuser('limit11');
  insert into public.claim_attempts (user_id, status) select u, 'invalid' from generate_series(1, 11);
  perform pg_temp.expect('11 tries: still allowed', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  u := pg_temp.mkuser('limit-old');
  insert into public.claim_attempts (user_id, status, created_at) select u, 'invalid', now() - interval '61 seconds' from generate_series(1, 30);
  perform pg_temp.expect('tries older than a minute do not count', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  u := pg_temp.mkuser('limit-59');
  insert into public.claim_attempts (user_id, status, created_at) select u, 'invalid', now() - interval '59 seconds' from generate_series(1, 12);
  perform pg_temp.expect('12 tries within the last minute', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'rate_limited');
  u := pg_temp.mkuser('limit-other');
  perform pg_temp.expect('the limit is per account: another user is fine', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  -- 12 real scans in a row trip the limit on the 13th.
  u := pg_temp.mkuser('burst');
  for i in 1..12 loop
    perform pg_temp.expect('burst try ' || i, pg_temp.good(u, 'garbage ' || i, 'sky-ranch'), 'invalid');
  end loop;
  perform pg_temp.expect('burst try 13', pg_temp.good(u, 'garbage 13', 'sky-ranch'), 'rate_limited');

  -- 2. invalid beats already_earned (the holder sends a tampered code).
  perform pg_temp.expect('invalid beats already_earned', pg_temp.good(holder, bad, 'sky-ranch'), 'invalid');
  -- 3. already_earned beats closed.
  update public.landmarks set enabled = false where id = 'sky-ranch';
  perform pg_temp.expect('already_earned beats closed', pg_temp.good(holder, pg_temp.code(s, w), 'sky-ranch'), 'already_earned');
  -- 4. closed beats expired.
  perform pg_temp.expect('closed beats expired', pg_temp.good(pg_temp.mkuser('o1'), pg_temp.code(s, w - 50), 'sky-ranch'), 'closed');
  update public.landmarks set enabled = true where id = 'sky-ranch';
  -- 5. expired beats no_location, mock_location, weak_location and too_far.
  perform pg_temp.expect('expired beats no_location', pg_temp.claim(pg_temp.mkuser('o2'), pg_temp.code(s, w - 50), null, null), 'expired');
  perform pg_temp.expect('expired beats mock_location', pg_temp.claim(pg_temp.mkuser('o3'), pg_temp.code(s, w - 50), lat0, lng0, 5, true), 'expired');
  perform pg_temp.expect('expired beats too_far', pg_temp.claim(pg_temp.mkuser('o4'), pg_temp.code(s, w - 50), far, lng0), 'expired');
  -- 6. no_location beats mock and weak.
  perform pg_temp.expect('no_location beats mock_location', pg_temp.claim(pg_temp.mkuser('o5'), pg_temp.code(s, w), null, null, 5, true), 'no_location');
  perform pg_temp.expect('no_location beats weak_location', pg_temp.claim(pg_temp.mkuser('o6'), pg_temp.code(s, w), null, null, 900, false), 'no_location');
  -- 7. mock_location beats weak_location and too_far.
  perform pg_temp.expect('mock_location beats weak_location', pg_temp.claim(pg_temp.mkuser('o7'), pg_temp.code(s, w), lat0, lng0, 900, true), 'mock_location');
  perform pg_temp.expect('mock_location beats too_far', pg_temp.claim(pg_temp.mkuser('o8'), pg_temp.code(s, w), far, lng0, 5, true), 'mock_location');
  -- 8. weak_location beats too_far.
  perform pg_temp.expect('weak_location beats too_far', pg_temp.claim(pg_temp.mkuser('o9'), pg_temp.code(s, w), far, lng0, 900, false), 'weak_location');
  -- the printed sign follows the same order, minus the age rule
  perform pg_temp.expect('printed sign: the position rules still apply', (select pg_temp.claim(pg_temp.mkuser('o10'), pg_temp.pcode(p), far, lng0)), 'too_far');

  -- Every try except rate_limited was logged: one row per answer.
  perform pg_temp.expect('log has no rate_limited rows', (select count(*) from public.claim_attempts where status = 'rate_limited')::text, '0');
end $$;

-- Two scans at once cannot both win: the per-user lock and the primary key keep it to one medal.
do $$
declare u uuid := pg_temp.mkuser('double'); s uuid := pg_temp.mkstation('sky-ranch'); w bigint := pg_temp.win();
begin
  perform pg_temp.expect('first', pg_temp.good(u, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  begin
    insert into public.claims (user_id, landmark_id, station_id, distance_m) values (u, 'sky-ranch', s, 1);
    raise exception 'FAIL: a second medal for the same landmark was stored';
  exception when unique_violation then null; end;
end $$;
