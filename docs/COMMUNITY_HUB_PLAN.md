# Community Hub & Accountability Implementation Plan (v2.1 Implemented & Audited)

**Audit Scope:** Live Supabase project (`jrgpmcomvibgklmvnxud`), `feature/community-hub` codebase architecture, security/RLS/workflow logic, 2025-2026 global & local government child/privacy laws, Google Play & F-Droid store policies, Privacy Policy updates, Official Topic Circles discovery model, and future AmniQuest-from-AmniShield Supabase separation.

**Current Implementation Status (`feature/community-hub`):** Phases 0-7 are implemented in code and applied cleanly to live Supabase (`jrgpmcomvibgklmvnxud`), including private invite-only circles, zero-script Quest Recommendations, 15-minute FOSS `CommunityPollWorker`, TopAppBar Community Settings, per-group Edit dialogs, and curated Official Topic Circles (**My Circles** + **Explore** tabs with starter **Digital Detox** circle).

---

## 1. Executive Audit Verdict & Critical Fixes Summary

- **[CRITICAL] Missing Account Deletion (Google Play Blocker):** AmniQuest currently has no in-app or web account/data deletion flow (`UserInfoScreen.kt`, `SettingsScreen.kt`). Google Play's Data Safety & Account Deletion policy mandates both an in-app deletion path and a web deletion URL before shipping account-based social/community features.
- **[CRITICAL] `amniquest.profiles` Direct `UPDATE` Bypass:** Current RLS grants row owners unrestricted `UPDATE` on all columns, allowing a modified client to bypass `claim_username()` validation, reserved names, 30-day rename cooldowns, and any server-stored supervision/age flags via direct PostgREST `PATCH`.
- **[HIGH] Live Supabase Advisor Findings & Migration Drift (`jrgpmcomvibgklmvnxud`):**
  - `anon` and `authenticated` roles can execute `SECURITY DEFINER` trigger function `amniquest.log_username_change()` (`0028` / `0029` warnings).
  - HaveIBeenPwned leaked password protection is currently disabled in Supabase Auth.
  - Local migration `20261210030000_ai_feedback_metadata_only.sql` is not yet applied to live Supabase (`amniquest-ai-feedback` bucket still needs `file_size_limit = 0`).
- **[HIGH] Architecture Corrections vs. v1 Draft:**
  - `HomeScreen.kt` uses `NavHost` + `NestedScrollConnection` + `detectDragGestures`, NOT `HorizontalPager`.
  - AmniQuest uses `!userRepository.userInfo.isAnonymous && userRepository.isCloudSyncEnabled()`, NOT AmniShield's `SavedPreferencesLoader.MODE_STANDALONE`.
  - `BiometricPrompt` (`DEVICE_CREDENTIAL`) provides zero parental protection on a child's unlocked device; an app-level PBKDF2-600k Supervision PIN is required.
  - Primary Community sync/notifications MUST use FOSS `WorkManager` (`CommunitySyncWorker`) + `NotificationScheduler` across both `play` and `fdroid` flavors (never dependent on FCM).
- **[HIGH] Username Approval & Group Contradiction Fixed:** Freeze group-visible handles in `accountability_members.display_username` (updated only upon owner approval) instead of live-joining `profiles.username`.
- **[HIGH] Global Regulatory Alignment (2025-2026):** Default Cloud Community Hub to age-gated opt-in (`>= 16` / local digital-consent threshold; offline-first Supervised Mode for under-age users in v1) to comply cleanly with FTC COPPA Final Rule (deadline April 22, 2026), UK Children's Code & Online Safety Act, EU DSA Art. 28 / GDPR Art. 8, Australia Under-16 SMMA (Dec 10, 2025), and India DPDP Rules (2025).

---

## 2. Product Scope & Hard Non-Features Guarantee

- **Two-Tier Group Model:**
  1. **Private Invite-Only Closed Circles:** 1-on-1 pairs or small invite-only accountability groups (configurable cap: `2` to `25` members, default `12`), accessed via 7-day invite codes (owner approval) or opt-in `@username` invitations (invitee Accept/Decline).
  2. **Official Topic Circles (Curated Discovery):** Read-only topic circles curated exclusively by Al-Haq Studio (`amniquest.official_circles` + `amniquest.official_circle_recommendations`, seeded with `Digital Detox`) in the **Explore** tab. Aggregate daily pulse only (`member_count`, `checkins_today`); zero user-created public groups, zero stranger directories, zero `@usernames`, zero check-in timestamps, zero nudges, and zero push notifications.

### Explicit Non-Features (Enforced in Both UI and Database Schema)
- **NO live chat, NO direct messaging (DMs), NO free-text comments or replies.**
- **NO file sharing, NO photo, video, or audio uploads.** (AI Snap photos remain 100% on-device; zero Supabase Storage buckets are created or used for Community Hub.)
- **NO open feed, NO user-generated public groups, NO public profile browsing, NO scripts/HTML/WebViews/URLs inside quest recommendations.**

### Permitted Interactions Only
- **Opt-In Quest Completion Metadata Updates:** Quest title (or sanitized template/category label in Supervised Mode), completion status (`completed` / `skipped`), current streak count, local `checkin_date`, and server `completed_at`. Private written reflections (`SharedPreferences("local_reflections")`) and AI Snap photos NEVER leave the device.
- **Predefined Preset Encouragement Nudges Only:** Enforced by a strict Postgres enum/`CHECK` allowlist (`KEEP_GOING`, `GREAT_STREAK`, `REMINDER_TODAY`, `PROUD_OF_YOU`, `LETS_FINISH_STRONG`). Rate-limited to max **3 nudges per sender-recipient-group per 24 hours**, respecting recipient mute toggles, sender blocks, and quiet hours.

---

## 3. Codebase Architecture Corrections (Verified Against `feature/community-hub`)

### A. Navigation (`HomeScreen.kt`, `MainActivity.kt`, `RootRoute.kt`, `StatsHubScreen.kt`)
- **Gesture Architecture Fix:** `HomeScreen.kt` uses `NavHost` (`MainActivity.kt`) with `homeNestedScrollConnection` + `detectDragGestures`, NOT `HorizontalPager`.
- **Left-of-Home Rewiring:**
  - Currently, swiping left-to-right (`accumX > 28f` / `totalDragX > 28f`) invokes `openStatsHub()` -> `RootRoute.StatsHub.route`. Rewire this gesture to `openCommunityHub()` -> `RootRoute.CommunityHub.route`.
  - Keep the fixed `"Stats"` shortcut item in `HomeScreen.kt` (`displayShortcuts`) wired to `RootRoute.StatsHub.route`.
  - Place `CommunityHubScreen.kt` under `app/src/main/java/com/alhaq/amniquest/app/screens/community/` with mirrored swipe-left-to-return-Home (`dragX < -28f`), `AmniTopBar(onBack = ...)`, and `BackHandler`.
  - Remove the left-of-Home swipe-left pop gesture (`dragX < -28f`) from `StatsHubScreen.kt`, retaining standard `AmniTopBar` back navigation and system back handling.

### B. Offline / Local-Only Gate (`UserRepository.kt`)
- AmniQuest does NOT use AmniShield's `SavedPreferencesLoader.MODE_STANDALONE`.
- Gate ALL Community Hub network calls behind:
  `!userRepository.userInfo.isAnonymous && userRepository.isCloudSyncEnabled() && context.isOnline()`
- When anonymous, offline, or cloud sync is disabled, `CommunityHubScreen` emits zero network calls and displays either cached local state or an opt-in sign-in card (PIN-gated if Supervised Mode is active).

### C. Cross-Flavor Delivery & Push Notifications (`PlayPushProvider.kt`, `FdroidPushProvider.kt`, `SupabaseManager.kt`)
- `SupabaseManager.kt` installs `Auth`, `Storage`, and `Postgrest` (`defaultSchema = "amniquest"`) without `Realtime`; `firebase-messaging` exists solely in `playImplementation`.
- **Primary Delivery (100% FOSS across `play` and `fdroid`):** Pull-on-open + `WorkManager` periodic `CommunitySyncWorker` (`OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST`, respecting `isCloudSyncEnabled`, quiet hours, and `NetworkType.CONNECTED`) triggering local notifications via `NotificationScheduler`.
- **Optional Instant Trigger (`play` flavor only):** An audited Supabase Edge Function dispatches an opaque, data-only FCM wake-up ping (`{ "event": "community_sync" }`). NEVER include `@username`, quest titles, or minor metadata inside FCM payloads; the client pulls fresh data over authenticated TLS from Supabase.
- **Security Hardening Note:** Never mutate state (coins/gifts/quests) directly from unverified FCM payloads (also audit and harden pre-existing `FcmHandler.kt` independently).

### D. App-Level Parent Supervision PIN (Replacing `BiometricPrompt`)
- `HomeScreen.kt` Habit Privacy Mode uses `BiometricPrompt` with `BIOMETRIC_STRONG or DEVICE_CREDENTIAL`, which unlocks via the child's own device lock screen and provides zero parental isolation.
- Implement a dedicated app-level Supervision PIN (minimum 6 digits), hashed using PBKDF2-HMAC-SHA256 at `600,000` iterations (`v3$600000$<base64url-salt>$<base64url-hash>`, matching Amni ecosystem `PasswordHasher`), stored in Android Keystore / `EncryptedSharedPreferences`, with exponential brute-force backoff (lockout after 5 failed attempts) and parent-email/recovery reset.

### E. Room Database, Outbox & Backup Safety (`QuestDatabase`, `BackupManager.kt`)
- `QuestDatabase` is currently on v3 (`MIGRATION_2_3`). Add `MIGRATION_3_4` with dedicated entities (`AccountabilityGroupCache`, `QuestGroupLink`, `PendingCheckinOutbox`) instead of adding community columns directly onto `CommonQuestInfo`.
- Enforce idempotent check-in uploads via client-generated UUID `client_event_id` and server constraint `UNIQUE(user_id, quest_id, group_id, checkin_date)`.
- **Habit Privacy Mode Guard:** If `customizationInfo.habitPrivacyMode` is enabled, block or require explicit confirmation before enabling accountability sharing on a quest.
- **Backup Isolation:** Never export raw Supervision PIN hashes in cleartext backups; clear stale `QuestGroupLink` rows when restoring a backup onto a different account `user_id`.

### F. Single-Source ViewModels & Pre-Existing Repo Hygiene
- Keep all Community Hub ViewModels and UI strictly in `app/src/main/`.
- **Phase 0 Prerequisite:** Refactor pre-existing duplicate `LocalGeminiNanoValidator.kt` across `app/src/play/` and `app/src/fdroid/` behind a `src/main` interface (`GeminiNanoValidator`) bound via Hilt so `verify_flavor_sources` passes cleanly.
- Reconcile `.gitattributes` / LF normalization between `main` (`9b9f5fc`) and `feature/community-hub` (`d180e35`) before merging.

---

## 4. Live Supabase MCP Audit & Database Security Remediation (`jrgpmcomvibgklmvnxud`)

Verified findings from `supabase_mcp` (`get_advisors`, `get_issues`, `list_migrations`, `list_tables`):

1. **[WARN] `0028_anon_security_definer_function_executable`:** `amniquest.log_username_change()` currently allows `anon` execution via `/rest/v1/rpc/log_username_change`.
   - Remediation: `REVOKE ALL ON FUNCTION amniquest.log_username_change() FROM PUBLIC, anon, authenticated;` and move trigger/RLS helper functions to non-exposed schema `amniquest_private`. ([Database Linter 0028](https://supabase.com/docs/guides/database/database-linter?lint=0028_anon_security_definer_function_executable))
2. **[WARN] `0029_authenticated_security_definer_function_executable`:** `amniquest.claim_username(text)`, `amniquest.is_username_available(text)`, and `amniquest.log_username_change()` flagged.
   - Remediation: Enforce `(select auth.uid()) IS NOT NULL` AND `COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false` inside user-facing RPCs; move internal helpers out of exposed `amniquest` schema into `amniquest_private`. ([Database Linter 0029](https://supabase.com/docs/guides/database/database-linter?lint=0029_authenticated_security_definer_function_executable))
3. **[WARN] `auth_leaked_password_protection`:** Leaked password protection (HaveIBeenPwned check) is disabled in Supabase Auth.
   - Remediation: Enable Leaked Password Protection in Supabase Auth settings. ([Password Security Docs](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection))
4. **[HIGH] Unapplied Migration Drift:** `supabase/migrations/20261210030000_ai_feedback_metadata_only.sql` exists locally on `main`/`feature/community-hub` but is not in live `supabase_migrations`.
   - Remediation: Apply it immediately so `amniquest-ai-feedback` storage `file_size_limit = 0` is enforced in production.
5. **[CRITICAL] Unrestricted `UPDATE` on `amniquest.profiles`:** Authenticated users can currently `PATCH` `username` directly, bypassing `claim_username()`, reserved usernames, regex checks, and 30-day rename limits.
   - Remediation: Add a `BEFORE UPDATE` trigger `amniquest_private.protect_profile_columns()` rejecting direct client updates to `username`, `username_changed_at`, and governance columns unless executed by a trusted RPC/trigger context.

---

## 5. Hardened Supabase Schema, RLS & Workflow Logic (`amniquest` + `amniquest_private`)

### Schema & RLS Principles (Supabase 2026 Best Practices)
- Create non-exposed helper schema `amniquest_private` (`REVOKE ALL ON SCHEMA amniquest_private FROM PUBLIC, anon, authenticated;`).
- Wrap `auth.uid()` in `(select auth.uid())` for Postgres `initPlan` caching; index all RLS foreign keys.
- Use `TO authenticated` + explicit non-anonymous JWT check (`COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false`) on all Community Hub policies; never use deprecated `auth.role()`.
- Never self-query `accountability_members` inside `accountability_members` RLS (prevents infinite recursion); use `SECURITY DEFINER` membership helpers in `amniquest_private` (`is_active_group_member(uuid)`, `is_group_owner(uuid)`).
- Every `UPDATE` policy MUST have a matching `SELECT` policy and both `USING` and `WITH CHECK` clauses.

### Tables (All in `amniquest` Schema)
1. **`amniquest.accountability_groups`**
   - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
   - `name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 2 AND 48)`
   - `invite_code_hash TEXT UNIQUE NOT NULL` (hashed >=48-bit CSPRNG code; never returned to non-owners or exposed via `SELECT` RLS)
   - `invite_expires_at TIMESTAMPTZ NOT NULL`
   - `invite_revoked_at TIMESTAMPTZ`
   - `max_members INT NOT NULL DEFAULT 12 CHECK (max_members BETWEEN 2 AND 25)`
   - `created_by UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
2. **`amniquest.accountability_members`**
   - `group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE`
   - `user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `role TEXT NOT NULL CHECK (role IN ('owner', 'member'))`
   - `status TEXT NOT NULL CHECK (status IN ('pending', 'active', 'removed'))`
   - `display_username TEXT NOT NULL` (owner-approved handle snapshot displayed to group peers)
   - `pending_username TEXT` (populated automatically when member renames via `claim_username`)
   - `nudges_muted BOOLEAN NOT NULL DEFAULT FALSE`
   - `joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `PRIMARY KEY (group_id, user_id)` + indexes on `(user_id, status)` and `(group_id, status)`.
3. **`amniquest.accountability_checkins`**
   - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
   - `client_event_id UUID NOT NULL UNIQUE`
   - `group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE`
   - `user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `quest_id TEXT NOT NULL`
   - `quest_label TEXT NOT NULL CHECK (char_length(trim(quest_label)) BETWEEN 1 AND 48)`
   - `status TEXT NOT NULL CHECK (status IN ('completed', 'skipped'))`
   - `streak INT NOT NULL DEFAULT 0 CHECK (streak >= 0)`
   - `checkin_date DATE NOT NULL`
   - `completed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `UNIQUE (user_id, quest_id, group_id, checkin_date)`
   - 90-day retention TTL (`pg_cron` purge).
4. **`amniquest.accountability_nudges`** *(No free-text column, no file/attachment column)*
   - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
   - `group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE`
   - `sender_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `recipient_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `nudge_code TEXT NOT NULL CHECK (nudge_code IN ('KEEP_GOING', 'GREAT_STREAK', 'REMINDER_TODAY', 'PROUD_OF_YOU', 'LETS_FINISH_STRONG'))`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - 30-to-90-day retention TTL (`pg_cron` purge).
5. **`amniquest.accountability_requests`** *(Owner-Approval Queue & Activity Notices)*
   - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
   - `group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE`
   - `requester_user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `target_user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `request_type TEXT NOT NULL CHECK (request_type IN ('join_request', 'username_change', 'role_change', 'member_remove'))`
   - `payload JSONB NOT NULL DEFAULT '{}'::jsonb`
   - `status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'approved', 'rejected', 'expired'))`
   - `reviewed_by UUID REFERENCES auth.users(id) ON DELETE SET NULL`
   - `reviewed_at TIMESTAMPTZ`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
6. **`amniquest.accountability_blocks`**
   - `blocker_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `blocked_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - `PRIMARY KEY (blocker_id, blocked_id)`
   - Enforced in `SELECT` RLS on check-ins/nudges and inside `send_preset_nudge()`.
7. **`amniquest.accountability_reports`**
   - `id UUID PRIMARY KEY DEFAULT gen_random_uuid()`
   - `reporter_id UUID REFERENCES auth.users(id) ON DELETE SET NULL`
   - `group_id UUID REFERENCES amniquest.accountability_groups(id) ON DELETE SET NULL`
   - `reported_user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL`
   - `target_type TEXT NOT NULL CHECK (target_type IN ('group_name', 'username', 'quest_label', 'member'))`
   - `target_id TEXT NOT NULL`
   - `reason_code TEXT NOT NULL CHECK (reason_code IN ('harassment', 'inappropriate_name', 'impersonation', 'child_safety', 'spam', 'other'))`
   - `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
   - Retained up to 1 year for abuse/CSAE investigation, then purged.

### Solved Workflow Logic Edge Cases
- **Username Update & Owner Approval (Atomic):**
  - `claim_username(new_username)` enforces format (`^[a-z0-9_]{3,24}$`), reserved list, and 30-day cooldown via `amniquest.username_history`.
  - When a non-owner member changes username, all their active `accountability_members` rows set `pending_username = new_username` and insert a `username_change` row into `accountability_requests`. Group peers continue seeing `display_username` until the owner executes atomic RPC `review_accountability_request(request_id, decision)` (`SELECT ... FOR UPDATE`), which promotes `display_username := pending_username` and clears `pending_username`.
  - **Group Owner Rename:** If the group owner updates their own username, `display_username` updates immediately and inserts an informational notice (`@old is now @new`) so owners are never deadlocked waiting for self-approval.
- **Last Owner / Orphaned Group Prevention:** `leave_accountability_group(group_id)` RPC and a `BEFORE DELETE` trigger require transferring ownership to another active member before the sole owner leaves, or auto-promote the longest-tenured active member (deleting the group if 0 active members remain).
- **Username Invite Lookup:** Exact-match, rate-limited RPC only (`lookup_invitable_username(exact_handle)`); NEVER expose `ILIKE` directory browsing. Honors recipient's `allow_username_invites` flag (default `FALSE` everywhere; permanently `FALSE` in Supervised Mode).
- **Invite Redemption:** Rate-limited RPC `request_join_by_invite_code(code)` checks `invite_code_hash`, expiry, revocation, and `max_members` cap, creating a `pending` membership + `join_request` without revealing group details prior to owner approval.

---

## 6. Global & Local Government Compliance Matrix (2025-2026)

| Jurisdiction / Regulation | Key 2025-2026 Mandate | Impact on Community Hub | Required Control in AmniQuest |
| :--- | :--- | :--- | :--- |
| **US FTC COPPA Final Rule** (Full compliance deadline Apr 22, 2026; >$53k/violation) | Persistent IDs (`user_id`, FCM tokens), usernames, and push nudges for `< 13` require Verifiable Parental Consent (VPC), separate third-party consent, and written data retention limits (no indefinite storage). | Cloud `@username`, check-ins, and FCM push for `< 13` trigger full COPPA scope. | Neutral age gate; `< 13` routed to 100% offline local-only mode with zero cloud Community data unless VPC is implemented in v2; 90-day TTL on check-ins/nudges. |
| **US State Kids Privacy Laws** (CA, TX, NY, UT, MD, FL) | High privacy by default, data minimization, notification quiet hours, opt-in consent for known minors/teens. | Default-on sharing or late-night nudge pings violate state standards. | All discovery/sharing OFF by default; local quiet hours on `CommunitySyncWorker` notifications; zero ads/profiling. |
| **UK Children's Code & UK Online Safety Act** (Ofcom Codes 2025; relevant to `alhaq.uk`) | Standard 7 High Privacy by Default; Standard 13 Prohibition of dark-pattern nudges; OSA Children's Risk Assessment for any user-to-user text/interaction. | Group names, `@username` visibility, quest titles, and guilt-tripping opt-in prompts fall in scope. | Default-off discovery/sharing; neutral opt-in UX (no dark patterns); no chat/files; preset nudges; in-app Report/Block; complete DPIA + UK OSA Risk Assessment. |
| **EU GDPR Art. 8 & DSA Art. 28 Guidelines** (2025) | Age-appropriate consent (`13-16` by member state), safety by design, storage limitation (`Art. 5`), erasure (`Art. 17`), zero minor profiling. | Retaining check-ins indefinitely or exposing teen profiles fails GDPR/DSA. | 90-day auto-purge; instant in-app data/account deletion; zero algorithmic feed or behavioral profiling. |
| **Australia Online Safety Amendment (SMMA)** (Effective Dec 10, 2025) | Under-16 ban on social media accounts; parental consent cannot override the ban. | Must NOT resemble social media (no feed, no chat, no public profiles) AND must gate cloud social features under 16. | Non-social-media architecture (no feed/chat/comments) + age gate keeping `< 16` in offline-first habit/launcher mode. |
| **India DPDP Act & DPDP Rules** (2025) | Every user `< 18` is a child; verifiable parental consent (e.g., DigiLocker/adult token) required before processing child's personal data; zero behavioral monitoring. | Cloud tracking of under-18 users without verified parental consent is prohibited. | Gate Cloud Community Hub away from unverified under-18 accounts (or implement verified parental consent flow in v2). |

### Recommended v1 Launch Posture (Safest & Fastest Compliance Path)
1. **Neutral Age Screen:** Ask birth year/age neutrally during onboarding/Community Hub opt-in (never pre-selected, never nudging users to pick an older age).
2. **Under-Age / Supervised Offline-First Path (v1 Default):** Users below their jurisdiction's digital-consent threshold (default `< 16`, minimum `< 13` US / `< 18` India without VPC) use AmniQuest's full 100% offline launcher, local habits, on-device AI, and PIN-locked local Supervised Mode with **zero cloud Community Hub data collection**.
3. **Optional v2 Cloud Family Accountability for Minors:** Defer cloud minor groups until v2 when a dedicated Verifiable Parental Consent (VPC) workflow, Play Families Policy SDK audit, template-only quest label enforcement, and formal UK OSA Risk Assessment / DPIA are completed.

---

## 7. App Store Compliance Checklist (Google Play & F-Droid)

- **[CRITICAL] Google Play Account Deletion Policy:**
  - Each app owns and deletes only its own app profile and data.
  - Implement in-app deletion in `SettingsScreen.kt` (`"Delete AmniQuest Profile & Cloud Data"`), deleting ONLY the user's AmniQuest profile and cloud data (`amniquest.*` rows and `amniquest-avatars` object) and signing out locally—NEVER deleting the shared global Al-Haq Studio / AmniShield account (`auth.users` / `public.*`).
  - Deleting the global Al-Haq Studio ecosystem account across apps is handled exclusively in **AmniShield** (or the unified web portal `https://alhaq.uk/amniquest/delete-account`), where AmniShield enforces paid-subscription checks and explicit user consent.
  - Publish the web deletion request page at `https://alhaq.uk/amniquest/delete-account` and register it in Play Console Data Safety.
- **Google Play Child Safety Standards (CSAE Policy):**
  - Publish CSAE Zero-Tolerance & Child Safety Standards at `https://alhaq.uk/amniquest/child-safety`.
  - Provide in-app reporting (`accountability_reports`) and dedicated safety escalation contact (`safety@alhaq.uk`), and complete Play Console Child Safety declaration.
- **Google Play UGC Policy:**
  - Group names, `@usernames`, and custom quest titles constitute UGC. Enforce: (1) explicit Terms/Community Guidelines acceptance before creating/joining any group, (2) 1-tap Report & Block controls on every group/member/check-in, and (3) server-side moderation/removal ability.
- **Google Play Data Safety Form Updates:**
  - Disclose collection of `@username`, `user_id`, opt-in quest completion metadata, group memberships, preset nudge logs, block/report records, and Play-only FCM token; state TLS encryption in transit, zero ads/data-selling, and user-initiated deletion.
- **F-Droid Compliance:**
  - Zero proprietary GMS/Firebase/Play Billing dependencies; all Community Hub features remain strictly optional with full offline app functionality; clearly disclose optional server connectivity in F-Droid metadata.

---

## 8. Privacy Policy & Terms Updates (`alhaq.uk/amniquest/privacy`, `alhaq.uk/amniquest/terms`, App Screens)

1. **Update `https://alhaq.uk/amniquest/privacy` (`PrivacyPolicyActivity.kt` links here):**
   - **Zero Third-Party Ads & First-Party Ecosystem Promotion Only:** State clearly that AmniQuest and the wider Al-Haq Studio / Amni Ecosystem contain **no third-party ads or ad trackers**, while noting that apps may display **first-party promotions for Al-Haq Studio's own apps and services** without external tracking.
   - **Core Free for All vs. Gated Cloud Subscription (`AmniQuest Cloud & Community`):** Disclose that all core offline/local launcher, habit, and on-device AI features are free for all users, while **Cloud Sync** and **Community Hub** features are gated under a recurring subscription plan (no lifetime cloud tier), and are automatically unlocked on `fdroid` and `play` builds when a signed-in user already holds an active `amniquest_cloud` entitlement.
   - **Explicit No-Chat / No-File-Sharing Guarantee:** State explicitly that Community Hub supports **private invite-only circles** (opt-in quest metadata, safe zero-script recommendations, and predefined preset nudges) and **curated Al-Haq Studio Official Topic Circles** (aggregate daily participation counts only with zero usernames, zero nudges, and zero push alerts)—there is NO live chat, NO direct messaging, NO comments, NO file sharing, and private journals / AI Snap photos NEVER leave the device.
   - **Data Inventory & Retention Schedule:** Document exact data types, purposes, and automatic deletion windows (check-ins: 90 days; preset nudges: 30-90 days; abuse reports: up to 1 year; immediate deletion upon leaving group or account deletion).
   - **Children's Privacy & Supervised Mode:** Detail age thresholds, offline-first Supervised Mode, and parent deletion/contact procedure (`privacy@alhaq.uk` / `safety@alhaq.uk`).
   - **Push Notifications:** Disclose opaque FCM wake-up triggers on Play builds (zero personal content in payload) vs. periodic local polling on F-Droid builds.
2. **Update `https://alhaq.uk/amniquest/terms` & `TermsScreen.kt`:**
   - Add Community Guidelines banning CSAE, harassment, hate speech, impersonation, and offensive group/quest/username text.
   - Update `TermsScreen.kt` to link BOTH Terms of Service (`https://alhaq.uk/amniquest/terms`) AND Privacy Policy (`https://alhaq.uk/amniquest/privacy`), plus a just-in-time Community Guidelines consent prompt before first group create/join.

---

## 9. Future Migration & Separation: AmniQuest Standalone Supabase Project

**Conclusion:** Yes, AmniQuest can migrate cleanly off the shared Al-Haq Studio / AmniShield Supabase project (`jrgpmcomvibgklmvnxud`) whenever scale, billing, or governance warrants a dedicated backend.

- **Existing Isolation Advantage:** AmniQuest isolates all tables, views, triggers, and RPCs inside `amniquest` and `amniquest_private` (plus `amniquest-avatars` and `amniquest-ai-feedback` storage buckets) with **zero foreign keys referencing AmniShield's `public.*` tables**.
- **Single-Source Separation Blueprint (Central Auth + Data Split):** For the complete live asset inventory (`20` tables/views, `21` `auth.users` FKs to drop, storage buckets, Edge Function touchpoints, asymmetric `ES256` JWKS + Custom OIDC federation, and 6-phase runbook), see [docs/SUPABASE_PROJECT_SEPARATION_PLAN.md](SUPABASE_PROJECT_SEPARATION_PLAN.md).
- **Portability Rule:** Never add foreign keys or joins from `amniquest` to `public.*`, and never query `amniquest.user_app_directory` from client code.

---

## 10. Revised Implementation Phases & Verification Ledger

1. **Phase 0 — Security Hygiene & Pre-Requisites [COMPLETED]:**
   - Applied `20261210030000_ai_feedback_metadata_only.sql` and `20261213000000_phase0_security_and_amniquest_delete.sql` to live Supabase; moved `log_username_change()` to `amniquest_private`, added `protect_profile_columns()` trigger on `amniquest.profiles`, and hardened `is_username_available` / `claim_username`.
   - Refactored duplicate `LocalGeminiNanoValidator.kt` into `src/main` interface `GeminiNanoValidator` bound via Hilt; fixed `BootReceiver.kt` Hilt `@EntryPoint` initialization crash; reconciled `.gitattributes`.
2. **Phase 1 — Legal, Privacy Policy & Account Deletion [COMPLETED]:**
   - Updated `TermsScreen.kt` (links Privacy Policy + Terms + Community Guidelines acceptance) and implemented in-app **AmniQuest-only** profile & cloud data deletion (`amniquest.delete_my_amniquest_data()`) in `SettingsScreen.kt` (preserving the shared global Al-Haq Studio / AmniShield account).
3. **Phase 2 — Database Schema, RLS & RPCs (`amniquest` + `amniquest_private`) [COMPLETED]:**
   - Applied `20261213010000_community_hub_schema_rls_rpcs.sql` and `20261214000000_fix_community_table_grants.sql` covering all 7 private accountability tables, `amniquest_private` RLS helpers, rate-limited RPCs, 30-day username cooldown, atomic owner approval, and 90-day retention purge helpers.
4. **Phase 3 — Navigation, Onboarding & App-Level Supervision PIN [COMPLETED]:**
   - Rewired `HomeScreen.kt` left-to-right swipe to `RootRoute.CommunityHub.route`, kept `"Stats"` shortcut wired to `StatsHub`, and removed left-swipe pop on `StatsHubScreen.kt`.
   - Implemented `SupervisionManager` (neutral age gate, PBKDF2-600k Supervision PIN with 5-attempt exponential lockout) and integrated Safety & Privacy Defaults into `OnboardingScreen.kt` & `SetupProfile.kt`.
5. **Phase 4 & 5 — Community Hub UI, Groups, Invites, Outbox & FOSS Delivery [COMPLETED]:**
   - Implemented single-source `CommunityHubScreen.kt` & `CommunityHubViewModel.kt` in `app/src/main/`, Room `MIGRATION_3_4` (`AccountabilityGroupCache`, `QuestGroupLink`, `PendingCheckinOutbox`), opt-in quest sharing toggle in `CommonSetBaseQuest.kt`, outbox triggers in `ViewQuestVM.kt` & `HomeScreenViewModel.kt`, and FOSS `CommunitySyncWorker`.
6. **Phase 6 — `/grill-me` Private Circle Upgrades & Moderation Controls [COMPLETED]:**
   - Applied `20261214010000_community_recommendations_invites_settings.sql` & `20261214010500_align_recommendation_integration_ids.sql`.
   - Delivered invited-user Accept/Decline for `@username` invites, in-app-only muted group delivery (silencing phone alerts only), strict `is_blocked_pair` filtering everywhere, zero-script Group Quest Recommendations (`PendingRecommendationDraft` pre-filled Quest Setup, plain `Text` UI), 15-min FOSS `CommunityPollWorker`, per-group Edit dialog, TopAppBar Community Settings, sanitized errors (`ProfileAvatarManager.sanitizeProfileError`), and `ensureCloudProfileExists`.
7. **Phase 7 — Official Topic Circles (Public Curated Circles) [COMPLETED]:**
   - Applied `official_topic_circles` migrations (`20261214020000_official_topic_circles.sql`) creating read-only `official_circles` & `official_circle_recommendations`, user-scoped `official_circle_memberships` & `official_circle_daily_checkins`, aggregate-only RPCs (`list_official_circles`, `join_official_circle`, `leave_official_circle`, `record_official_circle_checkin`), expanded `delete_my_amniquest_data()`, and starter **Digital Detox** circle (`Screen-Free Evening`, `Morning Phone-Free Hour`).
   - Built **My Circles** + **Explore** `TabRow` UI in `CommunityHubScreen.kt`, `official:` outbox/check-in pipeline in `CommunityRepository.kt` & `CommonSetBaseQuest.kt`, and PIN-gated **"Allow Official Topic Circles"** toggle in `SupervisionManager.kt` + Community Settings (allowed by default even in Supervised Mode / Under-16 with aggregate-only privacy).
