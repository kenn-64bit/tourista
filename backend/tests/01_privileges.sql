-- Privileges: row security on with no policies, apps cannot touch tables, each function has the right audience.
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
declare t text; r text; p text; f record;
begin
  foreach t in array array['profiles','regions','landmarks','stations','claims','claim_attempts','pairing_attempts'] loop
    if not (select c.relrowsecurity from pg_class c where c.oid = ('public.' || t)::regclass) then
      perform pg_temp.fail('row security on ' || t, 'off', 'on');
    end if;
    foreach r in array array['anon','authenticated'] loop
      foreach p in array array['select','insert','update','delete','truncate','references','trigger'] loop
        if has_table_privilege(r, 'public.' || t, p) then
          perform pg_temp.fail(r || ' ' || p || ' on ' || t, 'allowed', 'denied');
        end if;
      end loop;
    end loop;
  end loop;
  perform pg_temp.expect('no policies exist', (select count(*) from pg_policies where schemaname = 'public')::text, '0');
  foreach r in array array['anon','authenticated'] loop
    foreach t in array array['public.claim_attempts_id_seq','public.pairing_attempts_id_seq'] loop
      if has_sequence_privilege(r, t, 'usage') or has_sequence_privilege(r, t, 'select') then
        perform pg_temp.fail(r || ' on ' || t, 'allowed', 'denied');
      end if;
    end loop;
  end loop;
end $$;

-- Direct table access is refused for real, not just on paper.
do $$
begin
  perform pg_temp.as_user(gen_random_uuid());
  set local role authenticated;
  begin perform 1 from public.claims; raise exception 'FAIL: authenticated read claims'; exception when insufficient_privilege then null; end;
  begin insert into public.profiles (id) values (gen_random_uuid()); raise exception 'FAIL: authenticated insert profiles'; exception when insufficient_privilege then null; end;
  begin update public.landmarks set enabled = false; raise exception 'FAIL: authenticated update landmarks'; exception when insufficient_privilege then null; end;
  set local role anon;
  begin perform 1 from public.landmarks; raise exception 'FAIL: anon read landmarks'; exception when insufficient_privilege then null; end;
  reset role;
end $$;

-- Who may call which function.
do $$
declare f text; r text;
  anon_ok constant text[] := array['server_time()', 'pair_station(text)'];
  user_ok constant text[] := array['server_time()', 'pair_station(text)', 'my_profile()', 'catalogue()', 'delete_my_account()',
    'claim_medal(text,double precision,double precision,double precision,boolean)', 'set_region_enabled(text,boolean)',
    'set_landmark_enabled(text,boolean)', 'create_station(text,boolean)', 'revoke_stations(text)'];
  internal constant text[] := array['lakbay_sign(bytea,text)', 'lakbay_safe_equal(text,text)', 'lakbay_window(timestamp with time zone)',
    'lakbay_distance_m(double precision,double precision,double precision,double precision)', 'lakbay_require_user()',
    'lakbay_require_admin()', 'lakbay_normalise_code(text)', 'handle_new_user()'];
begin
  foreach f in array user_ok loop
    if not has_function_privilege('authenticated', 'public.' || f, 'execute') then perform pg_temp.fail('authenticated may call ' || f, 'denied', 'allowed'); end if;
    if (f = any (anon_ok)) <> has_function_privilege('anon', 'public.' || f, 'execute') then
      perform pg_temp.fail('anon on ' || f, (not (f = any (anon_ok)))::text, (f = any (anon_ok))::text);
    end if;
  end loop;
  foreach f in array internal loop
    foreach r in array array['anon','authenticated'] loop
      if has_function_privilege(r, 'public.' || f, 'execute') then perform pg_temp.fail(r || ' may not call ' || f, 'allowed', 'denied'); end if;
    end loop;
  end loop;
end $$;

-- Every function we wrote has a fixed search_path; the ones the apps call run with the owner's rights.
do $$
declare f record;
begin
  for f in
    select p.proname, p.prosecdef, p.proconfig
      from pg_proc p
     where p.pronamespace = 'public'::regnamespace
       and not exists (select 1 from pg_depend d where d.objid = p.oid and d.deptype = 'e')
  loop
    if f.proconfig is null or not exists (select 1 from unnest(f.proconfig) c where c like 'search_path=%') then
      perform pg_temp.fail('search_path fixed on ' || f.proname, 'missing', 'set');
    end if;
  end loop;
  foreach f.proname in array array['my_profile','catalogue','delete_my_account','claim_medal','set_region_enabled','set_landmark_enabled',
                                   'create_station','revoke_stations','pair_station','handle_new_user'] loop
    if not (select p.prosecdef from pg_proc p where p.pronamespace = 'public'::regnamespace and p.proname = f.proname) then
      perform pg_temp.fail(f.proname || ' is security definer', 'no', 'yes');
    end if;
  end loop;
end $$;

-- The grant really works: a signed-in user can call claim_medal, an anonymous caller cannot.
do $$
declare s text;
begin
  perform pg_temp.as_user(pg_temp.mkuser('grantcheck'));
  set local role authenticated;
  s := (public.claim_medal('garbage', null, null, null, null)) ->> 'status';
  reset role;
  perform pg_temp.expect('authenticated call works', s, 'invalid');
  set local role anon;
  begin perform public.claim_medal('x', null, null, null, null); raise exception 'FAIL: anon called claim_medal';
  exception when insufficient_privilege then null; end;
  begin perform public.catalogue(); raise exception 'FAIL: anon called catalogue';
  exception when insufficient_privilege then null; end;
  perform public.server_time();
  reset role;
end $$;

-- The log holds no position.
do $$
begin
  perform pg_temp.expect('claim_attempts columns',
    (select string_agg(column_name, ',' order by ordinal_position) from information_schema.columns
      where table_schema = 'public' and table_name = 'claim_attempts'),
    'id,user_id,station_id,status,distance_m,created_at');
end $$;

-- A function added by a later migration is closed to the apps until someone grants it.
do $$
declare r text;
begin
  execute 'create function public.lakbay_future_function() returns int language sql as $f$ select 1 $f$';
  foreach r in array array['anon', 'authenticated'] loop
    if has_function_privilege(r, 'public.lakbay_future_function()', 'execute') then
      perform pg_temp.fail(r || ' on a function created later', 'allowed', 'denied');
    end if;
  end loop;
end $$;
