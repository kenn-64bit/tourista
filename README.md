# Lakbay

Two native Android apps and a Supabase backend for collecting medals at Cavite landmarks.
`LAKBAY_FINAL.md` is the spec and the source of truth. `AGENTS.md` has the rules for coding agents.

| Path | What it is |
|---|---|
| `core/` | Plain Kotlin: QR format and signing, distance and claim rules, landmark list, station logic |
| `platform/` | Android library: encrypted storage (`SecureStore`, Android Keystore + AES-GCM) |
| `app/` | Visitor app `ph.lakbay.medals`: auth, map, medals, scanner, profile, Manage landmarks |
| `station/` | Landmark tablet app `ph.lakbay.station`: pairing, changing QR, staff PIN, screen lock |
| `backend/` | Supabase SQL: `migrations/` and `tests/` |
| `tools/verify/`, `evals/` | Verification harness and scorecard (protected) |

## Build and check

```
./gradlew :app:assembleDebug :station:assembleDebug     # debug APKs (include demo mode)
python3 tools/verify/verify.py --mode full              # every check; exit 0 passed, 1 failed, 3 could not run
```

The SQL tests need Docker (they start a throwaway Postgres 17). Gradle and the emulator should not run at the same time on a small machine.

## Demo mode (debug builds only)

No Supabase project is connected yet. Debug builds use an offline demo backend; release builds have no backend and every call fails with "not configured", so they cannot pretend to award anything.

- Visitor app: demo accounts, demo catalogue and simulated claim results. The visitor app holds no station secret, so demo mode cannot check signatures: it recognises demo station ids and checks code age. Signature checks are proved by the SQL tests.
- Station app: pairing code `DEMO-0000` pairs with landmark 1, `DEMO-0003` with landmark 3, and so on up to 10. The tablet makes a random secret itself.
- Only the project URL and publishable key may ever go in the apps, from an untracked file. Never a `service_role` or `sb_secret_` key.

## Station staff PIN (an addition to the spec)

When pairing, staff choose a 4 to 8 digit PIN. Long-pressing the landmark name asks for it before showing the staff controls (lock the screen, disconnect). Five wrong tries shut the PIN prompt for 30 seconds. Only a salted PBKDF2 hash is stored, inside the encrypted store.

## Spec section 10 checks

Labels: **tested**, **tested in SQL or demo only**, **not run**. "SQL" means the tests in `backend/tests/` on a throwaway Postgres 17, not on a Supabase project. Last full run: `verify.py --mode full` passed (196 unit tests, 11 SQL test files), with two skips (no `.tla` or `.lean` specs exist).

| Check | Label | Evidence |
|---|---|---|
| Android and the server both reproduce the section 6 test vector | tested (Kotlin) and tested in SQL | `QrSpecVectorTest`; `backend/tests/04_claim_vector_and_awarded.sql` |
| Code scanned a minute later: `expired` | tested in SQL or demo only | `06_claim_rules_and_order.sql`; demo backend tests. No real photo and rescan. |
| Fresh code from Manila: `too_far` | tested in SQL or demo only | `06`, `10_claim_exact_limit.sql`. Fixed coordinates, not a real phone. |
| Mock location app on: `mock_location` | tested in SQL or demo only | `06`. **No real mock-location app was run**; the phone-side flag is untested on a device. |
| Edited or made-up code: `invalid` | tested in SQL or demo only | `05_claim_invalid.sql` |
| Second scan of the same landmark: `already_earned` | tested in SQL or demo only | `06` |
| Switched-off landmark or region: `closed`, hidden from collectors without the medal | tested in SQL or demo only | `06`, `07_admin_and_catalogue.sql` |
| Pairing code used twice: refused | tested in SQL or demo only | `08_stations_and_pairing.sql` |
| Non-admin calling an admin function: refused | tested in SQL or demo only | `01_privileges.sql`, `07` |
| Deleting an account erases its medals | tested in SQL or demo only | `09_delete_account.sql`. **Not run on Supabase** (its auth schema and the real delete flow). |

## Not run

- Any live Supabase project: sign-up, live email codes, password reset, real claims, account deletion on Supabase.
- Scanning a real tablet with a real phone; the camera and location paths on a device.
- Both apps on an emulator or device in this build. They were built and lint-checked, and the logic is unit tested, but the screens (map, scanner animation, medal flip, station screens) have not been seen running.
- Screenshot blocking and keep-screen-on on a real tablet (set in code, not observed).
- Section 11 (before launch): real phones and a real tablet, low-end phone performance, the decision about the flag on the Aguinaldo medal. All open.
- CI and `CODEOWNERS` are written but have not run (no GitHub repository yet).

## Known limits

- Android screen pinning can be exited by a visitor. A true kiosk needs a managed device.
- Android 16 can ignore orientation locks on tablets, so the station supports both orientations.
- The Aguinaldo medal uses the artwork with the flag, as the spec says. Switching to the flag-free image changes one file.
- Coordinates are used as written and still need checking on site.
- Spec limits: someone on site can relay the QR to a friend who fakes GPS (plan Play Integrity), and printed signs rely on GPS alone (plan NTAG 424 DNA tags).

## Needed from the owner

- A Supabase project, and the Supabase client wired in, before any live check can run.
- A GitHub repository, so CI and `CODEOWNERS` can run.
- Make yourself admin after first sign-up: `update public.profiles set is_admin = true where id = (select id from auth.users where email = 'you@example.com');`
