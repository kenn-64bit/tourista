# backend

Supabase SQL for Lakbay Medals: tables, functions and the 10 Cavite landmarks (spec sections 6, 7 and 9).
The server decides every claim. The apps can only call the functions listed below.

## Files

| File | What it does |
|---|---|
| `migrations/0001_schema.sql` | Tables. Row security on, **no policies**, all table access revoked from `anon` and `authenticated`. |
| `migrations/0002_functions.sql` | Helpers, the sign-up trigger and every function the apps call. All `security definer` with a fixed `search_path`. |
| `migrations/0003_seed_cavite.sql` | The region and 10 landmarks, generated from `LAKBAY_FINAL.md`. Safe to run again. |
| `tests/*.sql` | Tests. Run by `python3 tools/verify/verify.py --mode full` in a throwaway Postgres. |
| `concurrency_check.sh` | Parallel-scan check for the locks. Needs Docker. Run it by hand. |

## Apply to a Supabase project (not done yet: no project exists)

1. Create the project. In the SQL editor run the three migrations in order.
2. Auth, Email templates: put `{{ .Token }}` in "Confirm signup" and "Reset password" (the app asks for a code).
3. Set up a custom SMTP sender before launch.
4. Sign up in the app, then make yourself admin (the only way to become one):
   `update public.profiles set is_admin = true where id = (select id from auth.users where email = 'you@example.com');`
5. Put only the project URL and the publishable key in the apps. Never the secret or `service_role` key.
6. **Re-run the checks below on the real project** before trusting it.

## What the apps may call

| Function | Who | Notes |
|---|---|---|
| `my_profile()`, `catalogue()`, `delete_my_account()` | signed in | `catalogue()` hides closed landmarks from people without the medal; admins see everything |
| `claim_medal(payload, lat, lng, accuracy, mocked)` | signed in | Returns `{status}`, plus `landmark_id` only for `awarded` and `already_earned` |
| `set_region_enabled`, `set_landmark_enabled`, `create_station`, `revoke_stations` | admin | Others get SQLSTATE `42501`; signed-out callers get `28000` |
| `server_time()`, `pair_station(code)` | anyone | A tablet has no account |

Nothing else is executable: the helper functions (`lakbay_*`) are closed, and so is any function added later until
someone grants it.

## Decisions where the spec is silent

- A tablet's code (`LKB1`) is only accepted from a tablet station and a printed code (`LKP1`) only from a printed
  station. Otherwise a tablet's secret could be used to make permanent codes. A mismatch is `invalid`.
- `pair_station` returns `{ok:false, error}` instead of raising, so a failed try is still counted. Wrong, used,
  expired and revoked codes all give `invalid_pairing_code`. At most 30 tries a minute across everyone, then
  `too_many_attempts`. This stops guessing (8 symbols = 40 bits, one use, 24 hours) but means a bad actor can also
  block pairing for a minute at a time.
- Pairing codes are typed by hand: case, spaces and dashes are ignored. Only a SHA-256 of the code is stored.
- `create_station` for a printed sign returns the finished `LKP1` code, never the secret. It cannot be read again;
  make a new station if it is lost.
- A null or missing switch value turns a landmark or region **off**, never on.
- Missing or non-numeric accuracy counts as weak, a missing `mocked` flag counts as mocked, and an out-of-range
  or non-numeric position counts as no location.
- The distance is the same haversine with radius 6371000 m as `core/Geo.kt`. Allowed distance is
  `radius + min(accuracy, 75)`, and exactly on the limit is accepted (tested).

## Known limits

- `claim_attempts` is never pruned, and the 12-a-minute limit is per account, so many accounts bypass it. Plan
  cleanup and captcha or sign-up limits in Supabase Auth.
- A user deleted with `delete_my_account()` keeps a valid sign-in token until it expires; claims then fail safely.
- Accounts created before the sign-up trigger have no profile and get `no_profile` until one is added.

## Checks that only a real Supabase project can settle

The tests run against `tools/verify/sql/supabase_shim.sql`, which only imitates Supabase. Check on the real project:

- `auth.uid()` there reads the JSON in `request.jwt.claims`; the shim reads `request.jwt.claim.sub`.
- pgcrypto lives in schema `extensions` there (the functions include it in their `search_path`; the tests install it
  in `public`).
- Supabase's own default privileges grant new objects to `anon`, `authenticated` and `service_role`. After
  migrating, run `select has_function_privilege('anon', p.oid, 'execute') ... from pg_proc p` for the functions and
  confirm only the ones in the table above are executable.
- The migration role must be allowed to create a trigger on `auth.users` and delete from it.
- Anonymous sign-ins, if enabled in Auth, create accounts that count as signed in.
