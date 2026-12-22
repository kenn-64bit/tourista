-- Lakbay Medals: tables (spec section 9).
-- Row security is ON with NO policies, and all table privileges are revoked from the app roles, so the apps can
-- only call the functions in 0002_functions.sql. Run the files in order. This file is safe to run again.

create table if not exists public.profiles (
  id           uuid primary key references auth.users (id) on delete cascade,
  display_name text not null default 'Explorer' check (char_length(display_name) between 1 and 40),
  is_admin     boolean not null default false,
  created_at   timestamptz not null default now()
);

create table if not exists public.regions (
  id      text primary key check (id ~ '^[a-z]+(-[a-z]+)*$'),
  name    text not null,
  enabled boolean not null default true
);

create table if not exists public.landmarks (
  id          text primary key check (id ~ '^[a-z]+(-[a-z]+)*$'),
  region_id   text not null references public.regions (id),
  name        text not null,
  town        text not null,
  description text not null,
  lat         double precision not null check (lat between -90 and 90),
  lng         double precision not null check (lng between -180 and 180),
  radius_m    integer not null check (radius_m between 10 and 20000),
  enabled     boolean not null default true,
  sort_order  integer not null
);

-- A station is one tablet (printed = false) or one printed sign (printed = true) at a landmark.
-- The secret never leaves the server except once, to the tablet that pairs with it.
create table if not exists public.stations (
  id                 uuid primary key default gen_random_uuid(),
  landmark_id        text not null references public.landmarks (id),
  printed            boolean not null default false,
  secret             bytea not null check (octet_length(secret) = 32),
  pairing_code_hash  text,
  pairing_expires_at timestamptz,
  paired_at          timestamptz,
  revoked_at         timestamptz,
  created_at         timestamptz not null default now()
);
create index if not exists stations_landmark_idx on public.stations (landmark_id);

-- One medal per user per landmark.
create table if not exists public.claims (
  user_id     uuid not null references auth.users (id) on delete cascade,
  landmark_id text not null references public.landmarks (id),
  station_id  uuid not null references public.stations (id),
  distance_m  double precision not null,
  claimed_at  timestamptz not null default now(),
  primary key (user_id, landmark_id)
);

-- Every scan except a rate-limited one. Holds the status and the distance, never the position.
create table if not exists public.claim_attempts (
  id         bigint generated always as identity primary key,
  user_id    uuid not null references auth.users (id) on delete cascade,
  station_id uuid references public.stations (id),
  status     text not null check (status in ('invalid', 'already_earned', 'closed', 'expired', 'no_location',
                                             'mock_location', 'weak_location', 'too_far', 'awarded')),
  distance_m double precision,
  created_at timestamptz not null default now()
);
create index if not exists claim_attempts_user_time_idx on public.claim_attempts (user_id, created_at desc);

-- Failed and successful pairing tries, counted to slow down guessing of pairing codes.
create table if not exists public.pairing_attempts (
  id         bigint generated always as identity primary key,
  created_at timestamptz not null default now()
);

alter table public.profiles         enable row level security;
alter table public.regions          enable row level security;
alter table public.landmarks        enable row level security;
alter table public.stations         enable row level security;
alter table public.claims           enable row level security;
alter table public.claim_attempts   enable row level security;
alter table public.pairing_attempts enable row level security;

-- Supabase grants new tables to the app roles by default. Take that away, now and for future tables.
revoke all on all tables    in schema public from anon, authenticated;
revoke all on all sequences in schema public from anon, authenticated;
alter default privileges for role postgres in schema public revoke all on tables    from anon, authenticated;
alter default privileges for role postgres in schema public revoke all on sequences from anon, authenticated;
-- Functions are executable by everyone (PUBLIC) unless this says otherwise, and that default is not tied to a
-- schema. Without the first line a function added by a later migration would be callable by the apps.
alter default privileges for role postgres revoke execute on functions from public;
alter default privileges for role postgres in schema public revoke execute on functions from anon, authenticated;
