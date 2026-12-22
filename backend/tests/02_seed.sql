-- Seed: the region and the 10 Cavite landmarks of spec section 3.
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
declare diff int;
begin
  perform pg_temp.expect('one region', (select string_agg(id || ':' || name || ':' || enabled, ',') from public.regions), 'cavite:Cavite:true');
  perform pg_temp.expect('ten landmarks', (select count(*) from public.landmarks)::text, '10');
  select count(*) into diff from (
    (select * from (values
      ('aguinaldo-shrine','Aguinaldo Shrine','Kawit',14.4451,120.9070,150,1),
      ('tagaytay-picnic-grove','Tagaytay Ridge & Picnic Grove','Tagaytay City',14.1247,120.9978,500,2),
      ('corregidor','Corregidor Island','Cavite City',14.3882,120.5906,3500,3),
      ('sky-ranch','Sky Ranch Tagaytay','Tagaytay City',14.0953,120.9377,300,4),
      ('peoples-park','People''s Park in the Sky','Tagaytay City',14.1417,121.0219,300,5),
      ('kaybiang-tunnel','Kaybiang Tunnel','Ternate and Maragondon',14.2342,120.6341,400,6),
      ('pico-de-loro','Mt. Pico de Loro','Maragondon and Ternate',14.2139,120.6462,400,7),
      ('katungkulan-beach','Boracay de Cavite','Ternate',14.2670,120.6290,400,8),
      ('bonifacio-trial-house','Bonifacio Trial House','Maragondon',14.2743,120.7370,120,9),
      ('balite-falls','Balite Falls','Amadeo',14.2110,120.9224,250,10)
    ) v(id,name,town,lat,lng,radius,n)
    except select id, name, town, lat::numeric, lng::numeric, radius_m, sort_order from public.landmarks)
    union all
    (select id, name, town, lat::numeric, lng::numeric, radius_m, sort_order from public.landmarks
    except select * from (values
      ('aguinaldo-shrine','Aguinaldo Shrine','Kawit',14.4451,120.9070,150,1),
      ('tagaytay-picnic-grove','Tagaytay Ridge & Picnic Grove','Tagaytay City',14.1247,120.9978,500,2),
      ('corregidor','Corregidor Island','Cavite City',14.3882,120.5906,3500,3),
      ('sky-ranch','Sky Ranch Tagaytay','Tagaytay City',14.0953,120.9377,300,4),
      ('peoples-park','People''s Park in the Sky','Tagaytay City',14.1417,121.0219,300,5),
      ('kaybiang-tunnel','Kaybiang Tunnel','Ternate and Maragondon',14.2342,120.6341,400,6),
      ('pico-de-loro','Mt. Pico de Loro','Maragondon and Ternate',14.2139,120.6462,400,7),
      ('katungkulan-beach','Boracay de Cavite','Ternate',14.2670,120.6290,400,8),
      ('bonifacio-trial-house','Bonifacio Trial House','Maragondon',14.2743,120.7370,120,9),
      ('balite-falls','Balite Falls','Amadeo',14.2110,120.9224,250,10)
    ) v(id,name,town,lat,lng,radius,n))
  ) d;
  perform pg_temp.expect('seed equals spec table', diff::text, '0');
  perform pg_temp.expect('all landmarks start open', (select count(*) from public.landmarks where enabled)::text, '10');
  perform pg_temp.expect('every landmark has a description', (select count(*) from public.landmarks where length(description) > 40)::text, '10');
  perform pg_temp.expect('no station exists yet', (select count(*) from public.stations)::text, '0');
end $$;
