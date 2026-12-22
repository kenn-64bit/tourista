-- Profiles: created on sign-up, never admin from sign-up data.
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
declare u uuid; p jsonb;
begin
  insert into auth.users (email, raw_user_meta_data) values ('a@test.invalid', '{"display_name": "  Ana  "}') returning id into u;
  perform pg_temp.as_user(u);
  p := public.my_profile();
  perform pg_temp.expect('profile created with trimmed name', p ->> 'display_name', 'Ana');
  perform pg_temp.expect('not admin by default', p ->> 'is_admin', 'false');

  insert into auth.users (email, raw_user_meta_data)
  values ('b@test.invalid', '{"is_admin": true, "isAdmin": true, "role": "admin", "admin": true, "display_name": "Mallory"}') returning id into u;
  perform pg_temp.as_user(u);
  perform pg_temp.expect('sign-up data cannot make an admin', public.my_profile() ->> 'is_admin', 'false');

  insert into auth.users (email, raw_user_meta_data) values ('c@test.invalid', '{}') returning id into u;
  perform pg_temp.as_user(u);
  perform pg_temp.expect('default display name', public.my_profile() ->> 'display_name', 'Explorer');

  insert into auth.users (email, raw_user_meta_data) values ('d@test.invalid', jsonb_build_object('display_name', repeat('x', 100))) returning id into u;
  perform pg_temp.as_user(u);
  perform pg_temp.expect('name cut to 40 characters', length(public.my_profile() ->> 'display_name')::text, '40');

  insert into auth.users (email, raw_user_meta_data) values ('e@test.invalid', '{"display_name": "   "}') returning id into u;
  perform pg_temp.as_user(u);
  perform pg_temp.expect('blank name falls back', public.my_profile() ->> 'display_name', 'Explorer');

  perform pg_temp.as_user(null);
  perform pg_temp.expect_err('my_profile needs sign-in', 'select public.my_profile()', '28000');
  perform pg_temp.expect_err('catalogue needs sign-in', 'select public.catalogue()', '28000');
  perform pg_temp.expect_err('claim needs sign-in', 'select public.claim_medal(''x'', 1, 1, 1, false)', '28000');
  perform pg_temp.expect_err('delete needs sign-in', 'select public.delete_my_account()', '28000');
end $$;
