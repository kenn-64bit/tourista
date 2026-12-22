-- Deleting an account erases it, its medals and its history, and nobody else's.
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
  a uuid := pg_temp.mkuser('leaving'); b uuid := pg_temp.mkuser('staying'); s uuid := pg_temp.mkstation('sky-ranch'); w bigint := pg_temp.win();
  s2 uuid := pg_temp.mkstation('corregidor');
begin
  perform pg_temp.expect('a earns', pg_temp.good(a, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('a earns another', pg_temp.good(a, pg_temp.code(s2, w), 'corregidor'), 'awarded');
  perform pg_temp.expect('a has a failed try too', pg_temp.good(a, 'garbage', 'sky-ranch'), 'invalid');
  perform pg_temp.expect('b earns', pg_temp.good(b, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  perform pg_temp.expect('before: a has 2 medals', (select count(*) from public.claims where user_id = a)::text, '2');

  perform pg_temp.as_user(a);
  perform public.delete_my_account();

  perform pg_temp.expect('account gone', (select count(*) from auth.users where id = a)::text, '0');
  perform pg_temp.expect('profile gone', (select count(*) from public.profiles where id = a)::text, '0');
  perform pg_temp.expect('medals erased', (select count(*) from public.claims where user_id = a)::text, '0');
  perform pg_temp.expect('scan history erased', (select count(*) from public.claim_attempts where user_id = a)::text, '0');
  perform pg_temp.expect('the other user is untouched', (select count(*) from public.claims where user_id = b)::text || (select count(*) from public.claim_attempts where user_id = b)::text || (select count(*) from public.profiles where id = b)::text, '111');
  perform pg_temp.expect('stations are untouched', (select count(*) from public.stations where id in (s, s2))::text, '2');
  perform pg_temp.expect_err('a deleted account has no profile', 'select public.my_profile()', 'P0002');

  -- one user cannot delete another: the function takes no argument and only acts on the signed-in caller
  perform pg_temp.as_user(b);
  perform public.delete_my_account();
  perform pg_temp.expect('b is gone too, by b', (select count(*) from auth.users where id in (a, b))::text, '0');
  perform pg_temp.expect('no medals remain for either', (select count(*) from public.claims)::text, '0');
end $$;
