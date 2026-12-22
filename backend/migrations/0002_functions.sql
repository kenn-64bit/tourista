-- Lakbay Medals: functions (spec sections 6, 7 and 9). Run after 0001_schema.sql. Safe to run again.
-- Every function is SECURITY DEFINER with a fixed search_path. Nothing here trusts the phone: the server
-- checks the signature, the clock, the switches and the distance, in the order of spec section 7.

-- ---------------------------------------------------------------- internal helpers (not callable by the apps)

-- 22-character signature: first 16 bytes of HMAC-SHA256, base64url without padding (spec section 6).
create or replace function public.lakbay_sign(secret bytea, signed_text text)
returns text language sql immutable set search_path = public, extensions, pg_temp as $$
  select translate(
           rtrim(replace(encode(substring(hmac(convert_to(signed_text, 'UTF8'), secret, 'sha256') from 1 for 16), 'base64'), E'\n', ''), '='),
           '+/', '-_')
$$;

-- Compares two texts without leaking where they differ: both are hashed with a fresh random key first.
create or replace function public.lakbay_safe_equal(a text, b text)
returns boolean language plpgsql volatile set search_path = public, extensions, pg_temp as $$
declare k bytea := gen_random_bytes(16);
begin
  return hmac(convert_to(coalesce(a, ''), 'UTF8'), k, 'sha256') = hmac(convert_to(coalesce(b, ''), 'UTF8'), k, 'sha256')
         and a is not null and b is not null;
end $$;

-- 15-second window: floor(unix seconds / 15), as bigint.
create or replace function public.lakbay_window(at timestamptz default now())
returns bigint language sql stable set search_path = public, pg_temp as $$
  select floor(extract(epoch from at) / 15)::bigint
$$;

-- Haversine distance in metres. Double precision and radius 6371000, the same as core/Geo.kt.
create or replace function public.lakbay_distance_m(lat1 double precision, lng1 double precision,
                                                    lat2 double precision, lng2 double precision)
returns double precision language plpgsql immutable set search_path = public, pg_temp as $$
declare
  p1 double precision := radians(lat1);
  p2 double precision := radians(lat2);
  dp double precision := p2 - p1;
  dl double precision := radians(lng2 - lng1);
  h  double precision;
begin
  h := sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2);
  return 2 * 6371000.0 * asin(least(1.0, sqrt(h)));
end $$;

create or replace function public.lakbay_require_user()
returns uuid language plpgsql stable set search_path = public, pg_temp as $$
declare u uuid := auth.uid();
begin
  if u is null then
    raise exception 'not_signed_in' using errcode = '28000';
  end if;
  return u;
end $$;

create or replace function public.lakbay_require_admin()
returns uuid language plpgsql stable security definer set search_path = public, pg_temp as $$
declare u uuid := public.lakbay_require_user();
begin
  if not exists (select 1 from public.profiles p where p.id = u and p.is_admin) then
    raise exception 'forbidden' using errcode = '42501';
  end if;
  return u;
end $$;

-- Pairing codes are typed by hand: ignore case, spaces and dashes.
create or replace function public.lakbay_normalise_code(code text)
returns text language sql immutable set search_path = public, pg_temp as $$
  select upper(regexp_replace(coalesce(code, ''), '[^0-9A-Za-z]', '', 'g'))
$$;

-- ---------------------------------------------------------------- new users

-- Creates the profile row. Display name comes from sign-up data; is_admin never does.
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public, pg_temp as $$
declare n text := left(btrim(coalesce(new.raw_user_meta_data ->> 'display_name', '')), 40);
begin
  insert into public.profiles (id, display_name, is_admin)
  values (new.id, case when n = '' then 'Explorer' else n end, false)
  on conflict (id) do nothing;
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- ---------------------------------------------------------------- signed-in functions

create or replace function public.my_profile()
returns jsonb language plpgsql stable security definer set search_path = public, pg_temp as $$
declare u uuid := public.lakbay_require_user(); r jsonb;
begin
  select jsonb_build_object('id', p.id, 'display_name', p.display_name, 'is_admin', p.is_admin)
    into r from public.profiles p where p.id = u;
  if r is null then
    raise exception 'no_profile' using errcode = 'P0002';
  end if;
  return r;
end $$;

-- What the caller may see: open landmarks, plus any whose medal they hold. Admins see everything.
create or replace function public.catalogue()
returns jsonb language plpgsql stable security definer set search_path = public, pg_temp as $$
declare
  u uuid := public.lakbay_require_user();
  v_admin boolean := exists (select 1 from public.profiles p where p.id = u and p.is_admin);
begin
  return jsonb_build_object(
    'regions', coalesce((
      select jsonb_agg(
               jsonb_build_object('id', r.id, 'name', r.name) ||
               case when v_admin then jsonb_build_object('enabled', r.enabled) else '{}'::jsonb end
               order by r.id)
        from public.regions r
       where v_admin or exists (
               select 1 from public.landmarks l
                where l.region_id = r.id
                  and ((l.enabled and r.enabled) or exists (select 1 from public.claims c where c.user_id = u and c.landmark_id = l.id)))
    ), '[]'::jsonb),
    'landmarks', coalesce((
      select jsonb_agg(
               jsonb_build_object(
                 'id', l.id, 'region_id', l.region_id, 'name', l.name, 'town', l.town, 'description', l.description,
                 'lat', l.lat, 'lng', l.lng, 'radius_m', l.radius_m, 'sort_order', l.sort_order,
                 'open', (l.enabled and r.enabled),
                 'earned', (c.user_id is not null), 'earned_at', c.claimed_at) ||
               case when v_admin then jsonb_build_object('enabled', l.enabled, 'region_enabled', r.enabled) else '{}'::jsonb end
               order by l.sort_order)
        from public.landmarks l
        join public.regions r on r.id = l.region_id
        left join public.claims c on c.user_id = u and c.landmark_id = l.id
       where v_admin or (l.enabled and r.enabled) or c.user_id is not null
    ), '[]'::jsonb));
end $$;

-- Erases the caller's account. Medals, profile and scan history go with it (on delete cascade).
create or replace function public.delete_my_account()
returns void language plpgsql security definer set search_path = public, pg_temp as $$
declare u uuid := public.lakbay_require_user();
begin
  delete from auth.users where id = u;
end $$;

-- The server decides every claim. Order and answers: spec section 7, first match wins.
create or replace function public.claim_medal(payload text, lat double precision, lng double precision,
                                              accuracy double precision, mocked boolean)
returns jsonb language plpgsql security definer set search_path = public, extensions, pg_temp as $$
declare
  c_uuid constant text := '[0123456789abcdef]{8}-[0123456789abcdef]{4}-[0123456789abcdef]{4}-[0123456789abcdef]{4}-[0123456789abcdef]{12}';
  c_sig  constant text := '[ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789_-]{22}';
  v_uid uuid := public.lakbay_require_user();
  v_status text;
  v_distance double precision;
  v_station public.stations%rowtype;
  v_found boolean := false;
  v_landmark public.landmarks%rowtype;
  v_parts text[];
  v_signed text;
  v_given text;
  v_window bigint;
  v_printed boolean;
begin
  -- One scan at a time per user, so the rate limit and the one-medal rule cannot be raced.
  perform pg_advisory_xact_lock(hashtextextended(v_uid::text, 0));

  if (select count(*) from public.claim_attempts a
       where a.user_id = v_uid and a.created_at > now() - interval '1 minute') >= 12 then
    return jsonb_build_object('status', 'rate_limited');  -- not logged
  end if;

  -- Format, signature, station. Anything wrong is "invalid".
  v_status := 'invalid';
  if payload is not null and payload ~ '^[\x21-\x7e]{1,200}$' then
    v_parts := regexp_match(payload, '^LKB1\.(' || c_uuid || ')\.(0|[1-9][0-9]{0,14})\.(' || c_sig || ')$');
    if v_parts is not null then
      v_printed := false;
      v_signed := 'LKB1.' || v_parts[1] || '.' || v_parts[2];
      v_window := v_parts[2]::bigint;
      v_given := v_parts[3];
    else
      v_parts := regexp_match(payload, '^LKP1\.(' || c_uuid || ')\.(' || c_sig || ')$');
      if v_parts is not null then
        v_printed := true;
        v_signed := 'LKP1.' || v_parts[1];
        v_given := v_parts[2];
      end if;
    end if;
    if v_parts is not null then
      select * into v_station from public.stations s where s.id = v_parts[1]::uuid;
      v_found := found;
      -- A tablet only makes changing codes and a sign only makes printed ones, so a tablet's secret
      -- cannot be used to mint permanent codes.
      if v_found and v_station.revoked_at is null and v_station.printed = v_printed
         and public.lakbay_safe_equal(public.lakbay_sign(v_station.secret, v_signed), v_given) then
        v_status := null;
      end if;
    end if;
  end if;

  if v_status is null then
    select * into v_landmark from public.landmarks l where l.id = v_station.landmark_id;
    if exists (select 1 from public.claims c where c.user_id = v_uid and c.landmark_id = v_landmark.id) then
      v_status := 'already_earned';
    elsif not (select l.enabled and r.enabled from public.landmarks l
                 join public.regions r on r.id = l.region_id where l.id = v_landmark.id) then
      v_status := 'closed';
    elsif not v_printed and not ((public.lakbay_window() - v_window) between -1 and 2) then
      v_status := 'expired';
    elsif lat is null or lng is null or not (lat between -90 and 90) or not (lng between -180 and 180) then
      v_status := 'no_location';
    else
      v_distance := public.lakbay_distance_m(v_landmark.lat, v_landmark.lng, lat, lng);
      if mocked is distinct from false then
        v_status := 'mock_location';
      elsif accuracy is null or not (accuracy >= 0 and accuracy <= 150) then
        v_status := 'weak_location';
      elsif v_distance > v_landmark.radius_m + least(accuracy, 75) then
        v_status := 'too_far';
      else
        insert into public.claims (user_id, landmark_id, station_id, distance_m)
        values (v_uid, v_landmark.id, v_station.id, v_distance)
        on conflict (user_id, landmark_id) do nothing;
        v_status := case when found then 'awarded' else 'already_earned' end;
      end if;
    end if;
  end if;

  insert into public.claim_attempts (user_id, station_id, status, distance_m)
  values (v_uid, case when v_found then v_station.id end, v_status, v_distance);

  return jsonb_build_object('status', v_status) ||
         case when v_status in ('awarded', 'already_earned') then jsonb_build_object('landmark_id', v_landmark.id) else '{}'::jsonb end;
end $$;

-- ---------------------------------------------------------------- admin functions

create or replace function public.set_region_enabled(region_id text, is_on boolean)
returns jsonb language plpgsql security definer set search_path = public, pg_temp as $$
begin
  perform public.lakbay_require_admin();
  update public.regions r set enabled = coalesce(is_on, false) where r.id = region_id;
  if not found then
    raise exception 'not_found' using errcode = 'P0002';
  end if;
  return jsonb_build_object('id', region_id, 'enabled', coalesce(is_on, false));
end $$;

create or replace function public.set_landmark_enabled(landmark_id text, is_on boolean)
returns jsonb language plpgsql security definer set search_path = public, pg_temp as $$
begin
  perform public.lakbay_require_admin();
  update public.landmarks l set enabled = coalesce(is_on, false) where l.id = landmark_id;
  if not found then
    raise exception 'not_found' using errcode = 'P0002';
  end if;
  return jsonb_build_object('id', landmark_id, 'enabled', coalesce(is_on, false));
end $$;

-- Makes a tablet station (returns a one-time pairing code, valid 24 hours) or a printed sign
-- (returns the finished LKP1 code). The secret is never returned here.
create or replace function public.create_station(landmark_id text, is_printed boolean)
returns jsonb language plpgsql security definer set search_path = public, extensions, pg_temp as $$
declare
  c_alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';  -- 32 symbols, no I, O, 0, 1
  v_id uuid := gen_random_uuid();
  v_secret bytea := gen_random_bytes(32);
  v_code text := '';
  v_bytes bytea;
  i int;
begin
  perform public.lakbay_require_admin();
  if not exists (select 1 from public.landmarks l where l.id = landmark_id) then
    raise exception 'not_found' using errcode = 'P0002';
  end if;
  if coalesce(is_printed, false) then
    insert into public.stations (id, landmark_id, printed, secret, paired_at)
    values (v_id, landmark_id, true, v_secret, now());
    return jsonb_build_object('station_id', v_id, 'landmark_id', landmark_id,
                              'printed_code', 'LKP1.' || v_id || '.' || public.lakbay_sign(v_secret, 'LKP1.' || v_id));
  end if;
  v_bytes := gen_random_bytes(8);
  for i in 0..7 loop
    v_code := v_code || substr(c_alphabet, (get_byte(v_bytes, i) & 31) + 1, 1);
  end loop;
  insert into public.stations (id, landmark_id, printed, secret, pairing_code_hash, pairing_expires_at)
  values (v_id, landmark_id, false, v_secret, encode(digest(v_code, 'sha256'), 'hex'), now() + interval '24 hours');
  return jsonb_build_object('station_id', v_id, 'landmark_id', landmark_id,
                            'pairing_code', substr(v_code, 1, 4) || '-' || substr(v_code, 5, 4),
                            'pairing_expires_at', now() + interval '24 hours');
end $$;

create or replace function public.revoke_stations(landmark_id text)
returns integer language plpgsql security definer set search_path = public, pg_temp as $$
declare n integer;
begin
  perform public.lakbay_require_admin();
  update public.stations s set revoked_at = now() where s.landmark_id = revoke_stations.landmark_id and s.revoked_at is null;
  get diagnostics n = row_count;
  return n;
end $$;

-- ---------------------------------------------------------------- anyone

create or replace function public.server_time()
returns bigint language sql volatile set search_path = public, pg_temp as $$
  select (extract(epoch from clock_timestamp()) * 1000)::bigint
$$;

-- A tablet trades its one-time code for its secret. Wrong, used, expired and revoked codes all look the same.
-- Failures come back as a normal answer (not an error) so that the try is still counted.
create or replace function public.pair_station(code text)
returns jsonb language plpgsql security definer set search_path = public, extensions, pg_temp as $$
declare
  v_hash text := encode(digest(public.lakbay_normalise_code(code), 'sha256'), 'hex');
  v_station public.stations%rowtype;
  v_landmark_name text;
begin
  perform pg_advisory_xact_lock(hashtextextended('pair_station', 0));
  delete from public.pairing_attempts where created_at < now() - interval '1 day';
  if (select count(*) from public.pairing_attempts where created_at > now() - interval '1 minute') >= 30 then
    return jsonb_build_object('ok', false, 'error', 'too_many_attempts');
  end if;
  insert into public.pairing_attempts default values;

  select * into v_station from public.stations s
   where s.pairing_code_hash = v_hash and s.pairing_expires_at > now()
     and s.paired_at is null and s.revoked_at is null and not s.printed
   for update;
  if not found then
    return jsonb_build_object('ok', false, 'error', 'invalid_pairing_code');
  end if;

  update public.stations s set paired_at = now(), pairing_code_hash = null, pairing_expires_at = null where s.id = v_station.id;
  select l.name into v_landmark_name from public.landmarks l where l.id = v_station.landmark_id;
  return jsonb_build_object('ok', true, 'station_id', v_station.id, 'landmark_id', v_station.landmark_id,
                            'landmark_name', v_landmark_name, 'secret_hex', encode(v_station.secret, 'hex'));
end $$;

-- ---------------------------------------------------------------- who may call what

-- Start from nothing, then grant only what the apps need. (On a plain Postgres pgcrypto can live in this schema;
-- Supabase keeps it in "extensions". Either way it is only ever called from the functions above.)
revoke execute on all functions in schema public from public, anon, authenticated;

grant execute on function public.server_time()                                     to anon, authenticated;
grant execute on function public.pair_station(text)                                to anon, authenticated;
grant execute on function public.my_profile()                                      to authenticated;
grant execute on function public.catalogue()                                       to authenticated;
grant execute on function public.delete_my_account()                               to authenticated;
grant execute on function public.claim_medal(text, double precision, double precision, double precision, boolean) to authenticated;
grant execute on function public.set_region_enabled(text, boolean)                 to authenticated;
grant execute on function public.set_landmark_enabled(text, boolean)               to authenticated;
grant execute on function public.create_station(text, boolean)                     to authenticated;
grant execute on function public.revoke_stations(text)                             to authenticated;
