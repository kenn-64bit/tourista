-- Admin switches (server enforced) and what each kind of user can see in the catalogue.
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
  admin uuid := pg_temp.mkuser('admin', true); user1 uuid := pg_temp.mkuser('plain'); holder uuid := pg_temp.mkuser('holder');
  s uuid := pg_temp.mkstation('sky-ranch'); w bigint := pg_temp.win(); cat jsonb; calls text[]; c text; n int;
begin
  ----------------------------------------------------------------- only admins can call admin functions
  calls := array[
    'select public.set_region_enabled(''cavite'', false)', 'select public.set_landmark_enabled(''sky-ranch'', false)',
    'select public.create_station(''sky-ranch'', false)', 'select public.create_station(''sky-ranch'', true)', 'select public.revoke_stations(''sky-ranch'')'];
  perform pg_temp.as_user(user1);
  foreach c in array calls loop
    perform pg_temp.expect_err('non-admin refused: ' || c, c, '42501');
  end loop;
  perform pg_temp.as_user(null);
  foreach c in array calls loop
    perform pg_temp.expect_err('signed-out refused: ' || c, c, '28000');
  end loop;
  perform pg_temp.expect('nothing changed by the refused calls',
    (select count(*) from public.landmarks where enabled)::text || (select count(*) from public.regions where enabled)::text || (select count(*) from public.stations)::text, '1011');  -- 10 landmarks on, 1 region on, the test's own station
  -- Becoming admin only through the table (as the owner does in the SQL editor), never through a function.
  perform pg_temp.as_user(admin);
  perform pg_temp.expect('admin can switch a landmark', public.set_landmark_enabled('sky-ranch', false) ->> 'enabled', 'false');
  perform pg_temp.expect('the switch is stored', (select enabled::text from public.landmarks where id = 'sky-ranch'), 'false');
  perform pg_temp.expect('admin can switch it back', public.set_landmark_enabled('sky-ranch', true) ->> 'enabled', 'true');
  perform pg_temp.expect('admin can switch a region', public.set_region_enabled('cavite', false) ->> 'enabled', 'false');
  perform pg_temp.expect('region stored', (select enabled::text from public.regions where id = 'cavite'), 'false');
  perform public.set_region_enabled('cavite', true);
  perform pg_temp.expect_err('unknown landmark', 'select public.set_landmark_enabled(''nowhere'', true)', 'P0002');
  perform pg_temp.expect_err('unknown region', 'select public.set_region_enabled(''nowhere'', true)', 'P0002');
  perform pg_temp.expect_err('station at unknown landmark', 'select public.create_station(''nowhere'', true)', 'P0002');
  perform pg_temp.expect('a null switch value turns it off, never on', public.set_landmark_enabled('sky-ranch', null) ->> 'enabled', 'false');
  perform public.set_landmark_enabled('sky-ranch', true);
  -- is_admin cannot be changed through any exposed function
  perform pg_temp.as_user(user1);
  perform pg_temp.expect('still not admin', public.my_profile() ->> 'is_admin', 'false');

  ----------------------------------------------------------------- catalogue: collectors
  perform pg_temp.as_user(user1);
  cat := public.catalogue();
  perform pg_temp.expect('collector sees 10 open landmarks', jsonb_array_length(cat -> 'landmarks')::text, '10');
  perform pg_temp.expect('collector sees the region', jsonb_array_length(cat -> 'regions')::text, '1');
  perform pg_temp.expect('collector gets no switch details', (cat -> 'landmarks' -> 0 ? 'enabled')::text || (cat -> 'regions' -> 0 ? 'enabled')::text, 'falsefalse');
  perform pg_temp.expect('landmarks come in spec order', (select string_agg(x ->> 'id', ',' order by (x ->> 'sort_order')::int) from jsonb_array_elements(cat -> 'landmarks') x),
    'aguinaldo-shrine,tagaytay-picnic-grove,corregidor,sky-ranch,peoples-park,kaybiang-tunnel,pico-de-loro,katungkulan-beach,bonifacio-trial-house,balite-falls');
  perform pg_temp.expect('catalogue carries the fields the app shows',
    (select string_agg(k, ',' order by k) from jsonb_object_keys(cat -> 'landmarks' -> 3) k),
    'description,earned,earned_at,id,lat,lng,name,open,radius_m,region_id,sort_order,town');
  perform pg_temp.expect('nothing earned yet', (select count(*) from jsonb_array_elements(cat -> 'landmarks') x where (x ->> 'earned')::boolean)::text, '0');
  perform pg_temp.expect('the catalogue never contains a station secret',
    (cat::text like '%secret%')::text, 'false');

  -- holder earns Sky Ranch, then it is switched off
  perform pg_temp.expect('holder earns', pg_temp.good(holder, pg_temp.code(s, w), 'sky-ranch'), 'awarded');
  perform pg_temp.as_user(admin);
  perform public.set_landmark_enabled('sky-ranch', false);
  perform pg_temp.as_user(user1);
  cat := public.catalogue();
  perform pg_temp.expect('switched-off landmark is hidden from a collector without the medal', jsonb_array_length(cat -> 'landmarks')::text, '9');
  perform pg_temp.expect('...and is not in the list', (select count(*) from jsonb_array_elements(cat -> 'landmarks') x where x ->> 'id' = 'sky-ranch')::text, '0');
  perform pg_temp.as_user(holder);
  cat := public.catalogue();
  perform pg_temp.expect('a holder still sees it', jsonb_array_length(cat -> 'landmarks')::text, '10');
  perform pg_temp.expect('...marked earned and closed',
    (select (x ->> 'earned') || ':' || (x ->> 'open') from jsonb_array_elements(cat -> 'landmarks') x where x ->> 'id' = 'sky-ranch'), 'true:false');
  perform pg_temp.expect('...with the date', (select (x ->> 'earned_at') is not null from jsonb_array_elements(cat -> 'landmarks') x where x ->> 'id' = 'sky-ranch')::text, 'true');

  -- region off
  perform pg_temp.as_user(admin);
  perform public.set_landmark_enabled('sky-ranch', true);
  perform public.set_region_enabled('cavite', false);
  perform pg_temp.as_user(user1);
  cat := public.catalogue();
  perform pg_temp.expect('region off: a collector sees no landmarks', jsonb_array_length(cat -> 'landmarks')::text, '0');
  perform pg_temp.expect('region off: ...and no region', jsonb_array_length(cat -> 'regions')::text, '0');
  perform pg_temp.as_user(holder);
  cat := public.catalogue();
  perform pg_temp.expect('region off: a holder sees only their medal', (select string_agg(x ->> 'id', ',') from jsonb_array_elements(cat -> 'landmarks') x), 'sky-ranch');
  perform pg_temp.expect('region off: ...and its region', jsonb_array_length(cat -> 'regions')::text, '1');
  perform pg_temp.expect('region off: ...which is closed even though the landmark switch is on',
    (cat -> 'landmarks' -> 0 ->> 'open'), 'false');

  -- admins see everything, with the raw switches
  perform pg_temp.as_user(admin);
  cat := public.catalogue();
  perform pg_temp.expect('admin sees all 10 with the region off', jsonb_array_length(cat -> 'landmarks')::text, '10');
  perform pg_temp.expect('admin sees raw switches', (cat -> 'landmarks' -> 0 ->> 'enabled') || ':' || (cat -> 'landmarks' -> 0 ->> 'region_enabled') || ':' || (cat -> 'landmarks' -> 0 ->> 'open'), 'true:false:false');
  perform pg_temp.expect('admin sees region switch', cat -> 'regions' -> 0 ->> 'enabled', 'false');
  perform public.set_region_enabled('cavite', true);

  ----------------------------------------------------------------- stations: create and revoke
  perform pg_temp.as_user(admin);
  declare r jsonb; code text; sid uuid; sec text;
  begin
    r := public.create_station('sky-ranch', true);
    sid := (r ->> 'station_id')::uuid;
    sec := encode((select secret from public.stations where id = sid), 'hex');
    perform pg_temp.expect('printed station returns a finished code', (r ->> 'printed_code' ~ '^LKP1\.[0-9a-f-]{36}\.[A-Za-z0-9_-]{22}$')::text, 'true');
    perform pg_temp.expect('the finished code is the signed one', r ->> 'printed_code',
      'LKP1.' || sid || '.' || pg_temp.sign((select secret from public.stations where id = sid), 'LKP1.' || sid));
    perform pg_temp.expect('the secret is never returned', (r::text like '%' || sec || '%' or r::text like '%' || encode(pg_temp.secret_of(sid), 'base64') || '%')::text, 'false');
    perform pg_temp.expect('printed station is marked printed', (select printed::text from public.stations where id = sid), 'true');
    perform pg_temp.expect('and the server accepts its code', pg_temp.good(pg_temp.mkuser('printed-visitor'), r ->> 'printed_code', 'sky-ranch'), 'awarded');
    perform pg_temp.expect('a created secret is 32 random bytes', (select octet_length(secret)::text from public.stations where id = sid), '32');

    perform pg_temp.as_user(admin);
    r := public.create_station('sky-ranch', false);
    code := r ->> 'pairing_code';
    perform pg_temp.expect('tablet station returns a pairing code like ABCD-EFGH', (code ~ '^[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}$')::text, 'true');
    perform pg_temp.expect('the pairing code is not stored in clear',
      (select (pairing_code_hash is not null and pairing_code_hash !~* replace(code, '-', '') and length(pairing_code_hash) = 64)::text from public.stations where id = (r ->> 'station_id')::uuid), 'true');
    perform pg_temp.expect('the code lasts about 24 hours',
      (select (pairing_expires_at between now() + interval '23 hours 59 minutes' and now() + interval '24 hours 1 minute')::text from public.stations where id = (r ->> 'station_id')::uuid), 'true');
    perform pg_temp.expect('two stations never share a secret', (select count(distinct secret)::text from public.stations), (select count(*)::text from public.stations));
  end;

  -- revoke: a lost tablet or a shared sign
  declare a uuid := pg_temp.mkstation('kaybiang-tunnel'); b uuid := pg_temp.mkstation('kaybiang-tunnel', true); o uuid := pg_temp.mkstation('balite-falls');
  begin
    perform pg_temp.expect('before revoke the code works', pg_temp.good(pg_temp.mkuser('rv0'), pg_temp.code(a, w), 'kaybiang-tunnel'), 'awarded');
    perform pg_temp.as_user(admin);
    perform pg_temp.expect('revoke counts the stations it revoked', public.revoke_stations('kaybiang-tunnel')::text, '2');
    perform pg_temp.expect('revoke again finds nothing new', public.revoke_stations('kaybiang-tunnel')::text, '0');
    perform pg_temp.expect('tablet code refused after revoke', pg_temp.good(pg_temp.mkuser('rv1'), pg_temp.code(a, w), 'kaybiang-tunnel'), 'invalid');
    perform pg_temp.expect('printed code refused after revoke', pg_temp.good(pg_temp.mkuser('rv2'), pg_temp.pcode(b), 'kaybiang-tunnel'), 'invalid');
    perform pg_temp.expect('other landmarks are not affected', pg_temp.good(pg_temp.mkuser('rv3'), pg_temp.code(o, w), 'balite-falls'), 'awarded');
    perform pg_temp.expect('a station made after the revoke works', pg_temp.good(pg_temp.mkuser('rv4'), pg_temp.code(pg_temp.mkstation('kaybiang-tunnel'), w), 'kaybiang-tunnel'), 'awarded');
    perform pg_temp.expect('revoked_at is set', (select (revoked_at is not null)::text from public.stations where id = a), 'true');
  end;
end $$;
