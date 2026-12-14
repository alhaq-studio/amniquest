# AmniQuest Dedicated Supabase Project & Central Auth Separation Plan

**Status:** `[DEFERRED]` Reference Architecture & Migration Blueprint (NOT executed; discuss/review only)  
**Target Branch:** `feature/community-hub`  
**Live Audit Date:** 2026-12-14  
**Source Project Audited:** `jrgpmcomvibgklmvnxud` (Shared Al-Haq Studio / AmniShield + AmniQuest Supabase Project)

---

## 1. Timing & Decision Gate (Pre-Launch vs. Post-Play Store)

AmniQuest currently runs cleanly inside its own Postgres schemas (`amniquest` and `amniquest_private`) on `jrgpmcomvibgklmvnxud` with **zero foreign keys referencing AmniShield's `public.*` tables**, strict schema-level Row Level Security (RLS), and **$0 extra infrastructure cost**.

### Do NOT Migrate During Active Feature Development
- Your current account sign-in, Google Auth, 6-digit Email OTP, profile/quest/stats sync, and Community Hub all run on one unified project today.
- Splitting projects mid-development adds dual-client token plumbing and extra paid-tier overhead before you need it. (Remember: Supabase Free projects auto-pause after 7 days of inactivity; a production dedicated AmniQuest project requires a second Supabase Pro plan at ~$25/month.)

### Recommended Execution Gates
1. **[RECOMMENDED] Option A -- Right Before Public Play Store / F-Droid Launch (if funding a dedicated Pro project from day 1):**
   - Execute this separation during final pre-launch release prep while the database only holds ~3 test profiles.
   - Avoids migrating live production users or supporting legacy older Android builds (especially F-Droid users who update slower than Play Store) stuck pointing at `jrgpmcomvibgklmvnxud`.
2. **Option B -- Stay Shared Through Launch, Split When Scale/Billing Demands It:**
   - Launch on `jrgpmcomvibgklmvnxud`, keep `supabase/migrations/` clean (`0` cross-schema FKs to `public.*`), and execute this runbook later with an overlapping deprecation window for older app versions.

---

## 2. Exhaustive Live Audit Inventory (100% of AmniQuest Assets)

All assets below were audited directly against live Postgres (`jrgpmcomvibgklmvnxud`), Supabase Storage, Edge Functions, and the Android codebase on `2026-12-14`.

### A. Database Tables & Views (`20` objects in `amniquest` + `amniquest_private`)

| Schema | Object Name | Type | Live Count (`2026-12-14`) | Migration Action |
| :--- | :--- | :--- | :--- | :--- |
| `amniquest` | `profiles` | Table | `3` | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `quests` | Table | `17` | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `quest_stats` | Table | `51` | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `username_history` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `ai_feedback` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_groups` | Table | `1` | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_members` | Table | `1` | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_checkins` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_nudges` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_requests` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_blocks` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_reports` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_recommendations` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `accountability_recommendation_states` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `official_circles` | Table | `1` | `[TRANSFER]` Copy schema + seed rows |
| `amniquest` | `official_circle_memberships` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `official_circle_daily_checkins` | Table | -- | `[TRANSFER]` Copy schema + all rows |
| `amniquest` | `official_circle_recommendations` | Table | -- | `[TRANSFER]` Copy schema + seed rows |
| `amniquest_private` | `rate_limits` | Table | -- | `[TRANSFER]` Copy schema + rows |
| `amniquest` | `user_app_directory` | View | Admin view | `[KEEP ON CENTRAL]` Joins `auth.users`, `public.profiles`, `public.devices`, and `amniquest.profiles` |

### B. Functions, Triggers, RLS Policies & Canonical Migrations
- **Public RPCs (`19` `SECURITY DEFINER` functions in `amniquest`):**
  `claim_username(text)`, `create_accountability_group(text, integer)`, `delete_my_amniquest_data()`, `get_account_security_status()`, `invite_by_username(uuid, text)`, `is_username_available(text)`, `join_official_circle(uuid)`, `leave_accountability_group(uuid, uuid)`, `leave_official_circle(uuid)`, `list_my_blocked_users()`, `list_official_circles(date)`, `lookup_invitable_username(text)`, `recommend_quest_to_group(...)`, `record_official_circle_checkin(uuid, date)`, `rename_accountability_group(uuid, text)`, `request_join_by_invite_code(text)`, `review_accountability_request(uuid, text)`, `rotate_group_invite_code(uuid)`, `send_preset_nudge(uuid, uuid, text)`.
- **Private Helpers & Triggers (`9` functions in `amniquest_private`):**
  `check_rate_limit(uuid, text, integer, integer)`, `generate_invite_code()`, `hash_invite_code(text)`, `is_active_group_member(uuid)`, `is_blocked_pair(uuid, uuid)`, `is_group_owner(uuid)`, `log_username_change()`, `protect_profile_columns()`, `purge_expired_community_data()`.
- **Triggers (`2` triggers on `amniquest.profiles`, firing on `INSERT` and `UPDATE`):**
  `trg_amniquest_profiles_username_history` and `trg_amniquest_protect_profile_columns`.
- **RLS Policies (`47` total):** `42` policies across the `18` `amniquest.*` tables + `5` policies on `storage.objects` (`amniquest_private.rate_limits` has RLS enabled with zero client access).
- **Scheduled Jobs (`0`):** No `pg_cron` jobs exist in `jrgpmcomvibgklmvnxud` for AmniQuest (`cron` schema is not installed).
- **Local Versioned SQL Migrations (`12` files in `supabase/migrations/`):**
  1. `20261020000000_amniquest_backend_schema.sql`
  2. `20261210000000_amni_account_app_registry.sql`
  3. `20261210010000_amniquest_username_registry.sql`
  4. `20261210020000_username_history_trigger.sql`
  5. `20261210030000_ai_feedback_metadata_only.sql`
  6. `20261213000000_phase0_security_and_amniquest_delete.sql`
  7. `20261213010000_community_hub_schema_rls_rpcs.sql`
  8. `20261214000000_fix_community_table_grants.sql`
  9. `20261214010000_account_security_status_rpc.sql`
  10. `20261214010000_community_recommendations_invites_settings.sql`
  11. `20261214010500_align_recommendation_integration_ids.sql`
  12. `20261214020000_official_topic_circles.sql`

### C. Supabase Storage Buckets (`2`)
- `amniquest-avatars`: `public = true`, `file_size_limit = 5242880` (5 MB), allowed MIME types `image/jpeg`, `image/png`, `image/webp` (`1` live object at audit time; transfer preserving exact `<user_id>/...` keys).
- `amniquest-ai-feedback`: `public = false`, `file_size_limit = 0` (`0` live objects; metadata-only enforcement bucket).

### D. Edge Functions (`0` AmniQuest-Owned; `4` Shared Ecosystem Functions)
All 4 active Edge Functions on `jrgpmcomvibgklmvnxud` (`stripe-checkout`, `stripe-webhook`, `generate-license`, `delete-account`) belong to the shared Al-Haq Studio / AmniShield account & licensing layer.
- `[REQUIRED ON SPLIT]`: Update `delete-account` on the Central Auth project so that when a user permanently deletes their global Al-Haq Studio account from AmniShield or the web portal, `delete-account` also calls the dedicated AmniQuest project's admin/Edge cleanup endpoint (or SQL cleanup service) before deleting the `auth.users` row.

### E. Hidden `auth.users` Couplings (`3` Mandatory Refactors When Splitting)
Even though `amniquest` has **0 foreign keys to `public.*`**, audit found **`21` foreign keys to `auth.users(id)`** plus two Auth-schema queries:

1. **21 Foreign Keys Referencing `auth.users(id)`:**
   Because the new dedicated AmniQuest project will trust external JWTs from the Central Auth project via Custom OIDC, the new project's local `auth.users` table will be **empty** -- inserting any row would fail FK validation unless these 21 constraints are dropped:
   - `amniquest.profiles(id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.quests(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.quest_stats(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.username_history(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.ai_feedback(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_groups(created_by)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_members(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_checkins(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_nudges(sender_id, recipient_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_requests(requester_user_id, target_user_id, reviewed_by)` -> `auth.users(id)` (`CASCADE` / `SET NULL`)
   - `amniquest.accountability_blocks(blocker_id, blocked_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_reports(reporter_id, reported_user_id)` -> `auth.users(id)` (`ON DELETE SET NULL`)
   - `amniquest.accountability_recommendations(sender_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.accountability_recommendation_states(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.official_circle_memberships(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - `amniquest.official_circle_daily_checkins(user_id)` -> `auth.users(id)` (`ON DELETE CASCADE`)
   - *Fix on split:* Drop all 21 `auth.users(id)` FKs, keep indexed `uuid` columns protected by RLS `auth.uid()` checks, and optionally add internal FKs pointing child tables to `amniquest.profiles(id)` on the new database so per-user deletion cascades cleanly.
2. **`amniquest.get_account_security_status()`:**
   Queries `auth.users` directly for `encrypted_password` (`has_password`) and `email`.
   - *Fix on split:* Keep `has_password` + `email` status RPC on the Central Auth project (`authSupabase`), while keeping the 30-day username cooldown fields (`can_change_username`, `username_days_remaining`, `username_next_change_at`) in `amniquest.profiles` on the AmniQuest project (`dataSupabase`).
3. **`amniquest.user_app_directory`:**
   Joins `auth.users`, `public.profiles`, `public.devices`, and `amniquest.profiles`.
   - *Fix on split:* Leave this admin view on `jrgpmcomvibgklmvnxud` and drop the `amniquest.profiles` join once the old `amniquest` schema is retired.

### F. Android Client Touchpoints (`3` Files)
1. [backend/build.gradle.kts](../backend/build.gradle.kts) -- currently defines `SUPABASE_URL` and `SUPABASE_API_KEY` pointing to `jrgpmcomvibgklmvnxud`. On split, add `AMNIQUEST_DATA_SUPABASE_URL` and `AMNIQUEST_DATA_PUBLISHABLE_KEY`.
2. [app/src/main/java/com/alhaq/amniquest/core/SupabaseManager.kt](../app/src/main/java/com/alhaq/amniquest/core/SupabaseManager.kt) -- currently holds one `Supabase.supabase` client. On split, create `authSupabase` (Central Auth) and `dataSupabase` (Dedicated AmniQuest DB/Storage using `accessToken = { authSupabase.auth.currentAccessTokenOrNull() }`).
3. [app/src/main/java/com/alhaq/amniquest/backed/repositories/ProfileAvatarManager.kt](../app/src/main/java/com/alhaq/amniquest/backed/repositories/ProfileAvatarManager.kt) -- uses `Supabase.url` for `amniquest-avatars` uploads and public URL construction; switch to `dataSupabase` URL.

---

## 3. Central Account Architecture Across Separate Projects

Users keep **one global Al-Haq Studio account** (same `user_id` UUID, Email, Password, Google Auth link, and Supporter status) while AmniQuest data lives in an isolated database:

```
  +-----------------------------+
  |   AmniQuest Android App     |
  +--------------+--------------+
                 |
     +-----------+-----------+
     |                       |
     v (Sign-In, OTP,        v (Bearer JWT in Authorization header;
       Google, Password,       database, RPCs, Community Hub,
       Email Update)           Storage: amniquest-avatars)
+---------------------------+     JWKS Public Key      +---------------------------+
| Central Auth Project      |  --------------------->  | Dedicated AmniQuest       |
| (jrgpmcomvibgklmvnxud)    |  /.well-known/jwks.json  | Supabase Project          |
|                           |  (Verify ES256 sig only) |                           |
| - Private ES256 Sign Key  |                          | - Custom OIDC Integration |
| - auth.users & identities |                          | - amniquest.* tables      |
| - public.* (AmniShield)   |                          | - Restrictive iss RLS     |
+---------------------------+                          +---------------------------+
```

### Why Asymmetric Public Keys (`ES256` + JWKS) Cannot Be Forged
- Under default symmetric `HS256`, every service verifying JWTs needs the shared secret (anyone who learns it can mint arbitrary tokens).
- Switching Central Auth (`jrgpmcomvibgklmvnxud`) to **asymmetric JWT signing keys (`ES256` / `RS256`)** keeps the private signing key locked inside Central Auth's Supabase Auth server.
- Central Auth publishes ONLY the matching **public verification keys** at:
  `https://jrgpmcomvibgklmvnxud.supabase.co/auth/v1/.well-known/jwks.json`
- Anyone can read a public key to verify that a token signature came from Central Auth, **nobody can use the public key to forge a token**.
- **Billing Note:** Supabase bills Third-Party Auth usage per monthly active user (`MAU`) beyond the plan's included quota; factor that alongside the second Pro plan cost before splitting.

### Post-Quantum (PQ) Encryption & Signing Posture
1. **In Transit (TLS):** Standard modern HTTPS/TLS 1.3 stacks already negotiate hybrid post-quantum key exchange (such as X25519MLKEM768) where client/CDN support exists, protecting sessions against harvest-now-decrypt-later interception.
2. **JWT Signing (`ML-DSA` Readiness):** Supabase Auth does not yet expose native ML-DSA / NIST post-quantum JWT signing algorithms in Cloud Auth. Migrating from `HS256` to asymmetric JWKS + independent `sb_publishable_` / `sb_secret_` API keys today establishes cryptographic agility so you can rotate to post-quantum keys via JWKS cleanly once Supabase adds PQ signing support.
3. **E2EE / Local Backups:** Local encrypted backups (`BackupManager` PBKDF2-HMAC-SHA256 600k + AES-256-GCM) use 256-bit symmetric cryptography, which already retains strong 128-bit effective security against Grover's algorithm.

---

## 4. Safe Third-Party / Open-Source App API Guidelines

If you allow external open-source or third-party apps to read Community Hub / progress metadata without ever allowing them to modify AmniQuest app data, themes, or settings:

1. **NEVER Share `service_role` or `sb_secret_` Keys:** Those keys bypass all RLS with full admin read/write privileges.
2. **Keep Invite-Only & Zero Public Directories Intact:** Do NOT add public hashtag feeds or unauthenticated public `profiles` endpoints.
3. **Use Supabase OAuth 2.1 User Tokens + Scoped RLS (or Read-Only Edge Functions / Views):**
   - Enable Supabase **OAuth 2.1 Server** on the Central Auth project so third-party apps authenticate specific consenting users via PKCE (`client_id` claim embedded inside the JWT).
   - Add Postgres RLS policies checking `client_id` + `auth.uid()` (restricting external `client_id` tokens to `SELECT`-only views/tables and blocking `INSERT`/`UPDATE`/`DELETE` on `profiles`, `quests`, `accountability_*`, and settings).
   - Alternatively, expose dedicated read-only **Edge Functions** or **outgoing webhooks** that return only sanitized summary payloads.

---

## 5. Step-by-Step 6-Phase Migration Runbook (Future Execution Only)

### Phase 1 -- Prepare Central Auth Project (`jrgpmcomvibgklmvnxud`)
1. Switch JWT signing key from symmetric `HS256` to asymmetric **`ES256`** under **Authentication -> JWT Keys** (verify `https://jrgpmcomvibgklmvnxud.supabase.co/auth/v1/.well-known/jwks.json` serves the public key). Wait at least 20 minutes after edge key cache propagation before retiring legacy keys.
2. Create `sb_publishable_` and `sb_secret_` keys under **Settings -> API Keys**.
3. Confirm **`Custom Access Token`** claims preserve `sub` (`uuid`), `email`, `exp`, and `role = 'authenticated'`.
4. Add a small central Auth helper RPC (e.g., `public.get_central_auth_status()`) returning `{ has_password, email }` for `auth.uid()` so `LoginDetailsScreen` keeps working without touching the new AmniQuest DB's empty `auth.users`.

### Phase 2 -- Provision Dedicated AmniQuest Supabase Project
1. Create the new AmniQuest Supabase project in your target region.
2. Go to **Authentication -> Third-Party Auth -> Add provider -> Custom OIDC**:
   - **Issuer URL:** `https://jrgpmcomvibgklmvnxud.supabase.co/auth/v1`
3. Create storage buckets `amniquest-avatars` (public, 5 MB, `image/jpeg, image/png, image/webp`) and `amniquest-ai-feedback` (private, `file_size_limit = 0`).
4. Note whether you still use publishable keys (sent via `apikey` header) alongside the user's Central Auth Bearer JWT (`Authorization: Bearer <central_jwt>`).

### Phase 3 -- Deploy Adapted Schema & Restrictive Issuer RLS
1. Bundle an initial baseline migration for the new project derived from the 12 files in `supabase/migrations/`:
   - Expose `amniquest` in Data API **Exposed schemas** (`pgrst.db_schemas`).
   - Drop all `21` `FOREIGN KEY (...) REFERENCES auth.users(id)` constraints; keep indexed `uuid` columns and add cascade FKs to `amniquest.profiles(id)` on owned user tables where helpful.
   - Omit `amniquest.user_app_directory` and remove `auth.users` queries from `amniquest.get_account_security_status()`.
2. Add **`AS RESTRICTIVE`** Postgres RLS policies across every `amniquest.*` table and `storage.objects` policy checking the JWT issuer:
   ```sql
   ((SELECT auth.jwt() ->> 'iss') = 'https://jrgpmcomvibgklmvnxud.supabase.co/auth/v1')
   ```
   *(Prevents tokens from any local/unintended issuer from ever reading or writing AmniQuest rows.)*
3. Update `amniquest.delete_my_amniquest_data()` for cascading cleanup of owned `amniquest.*` records while leaving Central Auth untouched.

### Phase 4 -- Full Data & Storage Transfer (`Zero Data Loss`)
1. Briefly pause writes / schedule a short maintenance window during cutover.
2. Export `amniquest` and `amniquest_private` data only (preserving UUID primary keys, timestamps, invite hashes, username history, and official circles):
   ```bash
   pg_dump --data-only --schema=amniquest --schema=amniquest_private \
     --disable-triggers "<SOURCE_DB_URL>" > amniquest_data.sql
   ```
3. Import `amniquest_data.sql` into the new AmniQuest database cleanly.
4. Transfer every object from `amniquest-avatars` on `jrgpmcomvibgklmvnxud` into `amniquest-avatars` on the new project preserving exact `<user_id>/...` paths.
5. **Row-Count Parity Check:** Query `COUNT(*)` across all `19` migrated tables + `storage.objects` on both source and destination projects and confirm 100% parity before shipping client changes.

### Phase 5 -- Android Client Dual-Client Split & Global Delete Fan-Out
1. Update [backend/build.gradle.kts](../backend/build.gradle.kts) with `AMNIQUEST_DATA_SUPABASE_URL` and `AMNIQUEST_DATA_PUBLISHABLE_KEY`.
2. Split [SupabaseManager.kt](../app/src/main/java/com/alhaq/amniquest/core/SupabaseManager.kt) into:
   - `Supabase.authClient` -> `jrgpmcomvibgklmvnxud` (sign-in, Google Auth, 6-digit OTP, password/email updates, session refresh).
   - `Supabase.supabase` (data client) -> dedicated AmniQuest project URL + publishable key, initialized with `accessToken = { Supabase.awaitAccessToken() }` so every PostgREST / Storage / RPC call automatically sends the Central Auth JWT.
3. Verify [ProfileAvatarManager.kt](../app/src/main/java/com/alhaq/amniquest/backed/repositories/ProfileAvatarManager.kt) builds public avatar URLs using the new `data` project base URL (and keep a temporary fallback/rewrite for cached URLs during transition).
4. Update the Central Auth project's `delete-account` Edge Function to notify/purge the dedicated AmniQuest project whenever a user triggers global Al-Haq Studio account deletion from AmniShield or the web portal.

### Phase 6 -- Staging Verification, Cutover & Rollback
1. **End-to-End Verification Before Switching Prod:**
   - Sign in with email/password, OTP, and Google Auth on Central Auth -> verify `amniquest.profiles`, `quests`, `quest_stats`, Community Hub circles, `username_history` cooldown, and avatar uploads succeed on the new database with Central Auth JWTs.
   - Verify RLS rejects invalid/foreign issuers and keeps `amniquest_private` locked down.
   - Run Supabase Security & Performance Advisors (`get_advisors`) on the new project -> confirm zero critical findings.
2. **Rollback Guarantee:** Do NOT drop the `amniquest` schema or `amniquest-avatars` bucket on `jrgpmcomvibgklmvnxud` during the first release window; if any unforeseen client regression appears, the prior app build continues working against `jrgpmcomvibgklmvnxud` cleanly.
3. **Final Decommission (Post-Adoption):** Archive/export a final read-only backup of `jrgpmcomvibgklmvnxud`'s legacy `amniquest` schema once >= 99% of active clients are on the split build, drop the old `amniquest` join from `user_app_directory`, and archive legacy schema objects.
