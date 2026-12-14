# Unified Ecosystem Feedback, Feature Request & Opt-In Crash Reporting Contract

**Shared Supabase Project:** `jrgpmcomvibgklmvnxud` (`https://jrgpmcomvibgklmvnxud.supabase.co`)
**Migration:** [20261214123000_unified_app_feedback.sql](../supabase/migrations/20261214123000_unified_app_feedback.sql)
**Edge Function:** `submit-feedback` (`verify_jwt = false`, rate-limited)

---

## 1. Privacy & Separation Guarantees

1. **Zero Automatic Crash Uploads:** Neither AmniQuest nor AmniShield automatically uploads stack traces or diagnostic logs. Uncaught exceptions are captured strictly to local storage with PII redaction (stripping emails, `Bearer` tokens, raw JWTs `eyJ...`, passwords, API keys, and license keys).
2. **Next-Launch Opt-In Crash Prompt:** When `CrashLogger` records an uncaught exception, it sets a local `diagnostic_crash_state` flag. On the next launch, `MainActivity` presents a dismissible dialog (`Review & Report`, `View Logs`, or `Dismiss`) so nothing leaves the device without explicit user review and submission.
3. **Strict Isolation from `amniquest.ai_feedback`:** AI quest-verification quality ratings in `amniquest.ai_feedback` remain completely separate and untouched.
4. **Tiered Developer Routing:**
   - `feedback` and `feature_request`: stored strictly in `public.app_feedback` (zero emails triggered).
   - `bug_crash`: stored in `public.app_feedback` AND immediately triggers a Resend email alert to configured developer admins (`FEEDBACK_NOTIFY_EMAIL` or `public.profiles` where `is_developer_admin = true`), clearly identifying app, flavor, version, platform, device model, and OS environment.

---

## 2. Database Schema (`public.app_feedback`)

- **Table:** `public.app_feedback` (`RLS enabled`, `SELECT`-only for owners via `(select auth.uid()) = user_id` and `is_developer_admin = true`, writes exclusively through `service_role` inside `submit-feedback`).
- **Columns:**
  - `id uuid PRIMARY KEY`
  - `app_id text` (`amniquest` | `amnishield` | `amniblur` | `amni_ecosystem`)
  - `category text` (`feedback` | `feature_request` | `bug_crash`)
  - `title text` (`3..160` trimmed chars)
  - `description text` (`10..4000` trimmed chars)
  - `include_logs boolean`
  - `diagnostic_logs text` (`<= 32768` chars, re-sanitized server-side, `NULL` unless `include_logs = true`)
  - `app_version text`, `build_flavor text`, `platform text` (`android` | `extension` | `desktop` | `web` | `ios`)
  - `device_model text` (e.g. `Google Pixel 9`), `os_info text` (e.g. `Google Pixel 9 (Android 15, API 35)`)
  - `user_id uuid` (optional; resolved server-side from Bearer JWT if signed in, `NULL` for anonymous/offline-first reporters)
  - `contact_email text` (optional reply email explicitly entered by reporter)
  - `status text` (`open` | `triaged` | `in_progress` | `resolved` | `wont_fix`)
  - `submitter_hash text` (salted SHA-256 hash for 10/hour rate limiting; raw IP is never persisted)
  - `created_at`, `updated_at`

---

## 3. Shared `submit-feedback` HTTP API Contract

- **Endpoint:** `POST https://jrgpmcomvibgklmvnxud.supabase.co/functions/v1/submit-feedback`
- **Headers:**
  - `apikey: <SUPABASE_ANON_KEY>`
  - `Authorization: Bearer <USER_JWT_OR_ANON_KEY>`
  - `Content-Type: application/json`
- **JSON Request Body:**
  ```json
  {
    "app_id": "amniquest",
    "category": "bug_crash",
    "title": "Short summary (3-160 chars)",
    "description": "Detailed description (10-4000 chars)",
    "include_logs": true,
    "diagnostic_logs": "Sanitized diagnostic log excerpt (only when include_logs=true)",
    "app_version": "0.0.2-fdroid",
    "build_flavor": "fdroid",
    "platform": "android",
    "device_model": "Google Pixel 9",
    "os_info": "Google Pixel 9 (Android 15, API 35)",
    "contact_email": "optional@example.com"
  }
  ```
- **Response (`201 Created`):**
  ```json
  {
    "ok": true,
    "id": "uuid",
    "app_id": "amniquest",
    "category": "bug_crash",
    "device_model": "Google Pixel 9",
    "created_at": "2026-12-14T12:15:00.000Z"
  }
  ```

---

## 4. Client Integration Checklist

### AmniQuest (Completed in `d:\Dev\amniquest`)
- `AppDiagnosticLogger` / `CrashLogger` (`:core`): redacts emails, bearer tokens, raw JWTs (`eyJ...`), and secrets; records local `diagnostic_crash_state` pending review flag without uploading automatically.
- `FeedbackRepository` & `SupabaseFeedbackRemoteGateway` (`app/src/main/.../feedback/`): 100% FOSS JDK `HttpURLConnection`, works for both signed-in and anonymous users, strips logs unless `includeLogs == true`.
- `FeedbackHubScreen` & `FeedbackHubViewModel`: unified 3-category screen (`General Feedback`, `Recommend a Feature`, `Bug / Crash Report`) with device/app transparency, inline sanitized log preview dialog, local Copy/Share fallback, and merged Settings entry point (no duplicate legacy feedback/share widgets in Settings).
- `MainActivity`: next-launch dismissible crash prompt (`Review & Report`, `View Logs`, `Dismiss`).

### AmniShield Android (`amnishield-android` -- Pending Workspace Access)
When `amnishield-android` is opened in its own workspace/session:
1. Reuse the same `POST /functions/v1/submit-feedback` endpoint with `app_id = "amnishield"`, `platform = "android"`, `device_model`, `os_info`, `app_version`, and `build_flavor` (`playstore` or `fdroid`).
2. Add the same PII-scrubbing `AppDiagnosticLogger` + unreviewed-crash next-launch prompt (never auto-uploading logs in `fdroid` or `MODE_STANDALONE`).
3. Merge AmniShield's existing feedback/bug buttons into a single unified Feedback & Bug Hub with the same three categories (`feedback`, `feature_request`, `bug_crash`) and opt-in log preview.
