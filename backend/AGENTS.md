# backend rules

- Tables have row security on with no policies. Apps only call the functions in spec section 9.
- Every function sets a fixed `search_path`, and every table grant is revoked from `anon` and `authenticated`.
- The server decides the claim result, in the exact order of spec section 7.
- Tests live in `backend/tests/*.sql` and run in a throwaway Postgres with a small stand-in for Supabase
  (`tools/verify/sql/supabase_shim.sql`). They do not prove behaviour on a real Supabase project.
- Never write a real station secret or a `service_role` key into any file here.
