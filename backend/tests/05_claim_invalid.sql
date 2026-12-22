-- "invalid": bad format, bad signature, wrong kind of station, unknown or revoked station. Each in a fresh account.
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
  s uuid := pg_temp.mkstation('sky-ranch');          -- tablet
  p uuid := pg_temp.mkstation('sky-ranch', true);    -- printed sign
  dead uuid := pg_temp.mkstation('sky-ranch');
  other uuid := pg_temp.mkstation('aguinaldo-shrine');
  good text := pg_temp.code(s, pg_temp.win());
  pgood text := pg_temp.pcode(p);
  alphabet constant text := 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_';
  last_char text; idx int; alias text;
  sig text; w bigint := pg_temp.win(); n int := 0; c record;
  big_secret bytea := digest('another secret', 'sha256');
begin
  update public.stations set revoked_at = now() where id = dead;
  last_char := right(pgood, 1);
  idx := strpos(alphabet, last_char) - 1;
  alias := substr(alphabet, idx - (idx % 4) + ((idx % 4) + 1) % 4 + 1, 1);
  sig := pg_temp.sign(pg_temp.secret_of(s), 'LKB1.' || s || '.' || w);

  for c in
    select * from (values
      ('null payload', null::text),
      ('empty', ''),
      ('plain text', 'hello'),
      ('a web address', 'https://example.com/' || good),
      ('trailing newline', good || E'\n'),
      ('trailing space', good || ' '),
      ('leading space', ' ' || good),
      ('zero-width space at the end', good || U&'\200B'),
      ('upper-case uuid', replace(good, s::text, upper(s::text))),
      ('lower-case prefix', 'lkb1' || substr(good, 5)),
      ('wrong version', 'LKB2' || substr(good, 5)),
      ('uuid without dashes', replace(good, s::text, replace(s::text, '-', ''))),
      ('uuid in braces', replace(good, s::text, '{' || s || '}')),
      ('window with a leading zero', 'LKB1.' || s || '.0' || w || '.' || sig),
      ('window with a plus sign', 'LKB1.' || s || '.+' || w || '.' || sig),
      ('window in full-width digits', 'LKB1.' || s || '.' || translate(w::text, '0123456789', U&'\FF10\FF11\FF12\FF13\FF14\FF15\FF16\FF17\FF18\FF19') || '.' || sig),
      ('window in Arabic-Indic digits', 'LKB1.' || s || '.' || translate(w::text, '0123456789', U&'\0660\0661\0662\0663\0664\0665\0666\0667\0668\0669') || '.' || sig),
      ('window too long for a bigint', 'LKB1.' || s || '.9999999999999999.' || sig),
      ('window edited by one (signature kept)', 'LKB1.' || s || '.' || (w + 1) || '.' || sig),
      ('signature too short', left(good, length(good) - 1)),
      ('signature too long', good || 'A'),
      ('signature with a plus', left(good, length(good) - 1) || '+'),
      ('signature with a slash', left(good, length(good) - 1) || '/'),
      ('signature with padding', left(good, length(good) - 1) || '='),
      ('signature with a look-alike letter', left(good, length(good) - 1) || U&'\00E9'),
      ('one changed character', left(good, length(good) - 3) || case when substr(good, length(good) - 2, 1) = 'A' then 'B' else 'A' end || right(good, 2)),
      ('printed code with a window', 'LKP1.' || s || '.' || w || '.' || sig),
      ('changing code with the printed prefix', 'LKP1' || substr(good, 5)),
      ('printed sign shown as a changing code', 'LKB1.' || p || '.' || w || '.' || pg_temp.sign(pg_temp.secret_of(p), 'LKB1.' || p || '.' || w)),
      ('tablet shown as a printed sign', 'LKP1.' || s || '.' || pg_temp.sign(pg_temp.secret_of(s), 'LKP1.' || s)),
      ('printed code, last character spelled another way', left(pgood, length(pgood) - 1) || alias),
      ('right secret, other station id', replace(good, s::text, other::text)),
      ('station that does not exist', 'LKB1.00000000-0000-4000-8000-000000000000.' || w || '.' || pg_temp.sign(big_secret, 'LKB1.00000000-0000-4000-8000-000000000000.' || w)),
      ('wrong secret', 'LKB1.' || s || '.' || w || '.' || pg_temp.sign(big_secret, 'LKB1.' || s || '.' || w)),
      ('revoked station', pg_temp.code(dead, w)),
      ('huge payload', repeat('A', 10000)),
      ('only dots', '...'),
      ('embedded tab', replace(good, '.', E'\t'))
    ) v(label, payload)
  loop
    n := n + 1;
    perform pg_temp.expect('invalid: ' || c.label, pg_temp.good(pg_temp.mkuser('inv' || n), c.payload, 'sky-ranch'), 'invalid');
  end loop;
  perform pg_temp.expect('the loop ran every case', n::text, '38');

  -- Controls: the same codes, untouched, are accepted (so the failures above come from the edits).
  perform pg_temp.expect('control: good tablet code', pg_temp.good(pg_temp.mkuser('ok1'), good, 'sky-ranch'), 'awarded');
  perform pg_temp.expect('control: good printed code', pg_temp.good(pg_temp.mkuser('ok2'), pgood, 'sky-ranch'), 'awarded');

  -- An invalid try is logged, with the station when it is a known one, and never awards a medal.
  perform pg_temp.expect('revoked station try is logged against that station',
    (select count(*) from public.claim_attempts a where a.station_id = dead and a.status = 'invalid')::text, '1');
  perform pg_temp.expect('garbage try is logged without a station',
    (select count(*) from public.claim_attempts a where a.station_id is null and a.status = 'invalid')::text, '30');
end $$;
