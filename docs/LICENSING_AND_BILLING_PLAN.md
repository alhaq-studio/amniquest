# AmniQuest & Amni Ecosystem: Multi-App Cloud Licensing & Billing Plan

**Target Branch:** `feature/community-hub` (Phases 1-3 Completed; Phase 4 Edge Functions & Client Bridge Deployed -- Play Console Credentials Pending; Live Cutover Pending)
**Shared Supabase Project:** `jrgpmcomvibgklmvnxud` (`https://jrgpmcomvibgklmvnxud.supabase.co`)
**Stripe Billing Account:** Al-Haq Studio (`acct_1U1513KDfXKaRnaf` Sandbox -> `acct_1U14yUGZI6Bnx1FE` Live)
**Document Status:** Phases 1-3 Verified; Phase 4 Code & Edge Functions Deployed (awaiting Google Play Console SKUs, Cloud Service Account secret & RTDN secret)

---

## 1. Policy & Product Principles

1. **Zero Third-Party Ads + First-Party Ecosystem Promotion Only:**
   - AmniQuest and the wider Al-Haq Studio / Amni Ecosystem contain **NO third-party advertisements**, NO Google Ads / AdMob SDKs, NO external ad networks, and NO behavioral ad-tracking identifiers in any flavor (`fdroid` or `play`).
   - Apps and surfaces within the ecosystem may feature **first-party cross-promotion of Al-Haq Studio's own apps and services** (for example, highlighting AmniShield, AmniBlur, AmniGuard, or AmniQuest) without any external ad-network SDKs or cross-app advertising tracking.
   - All **Privacy Policies across the Amni Ecosystem** (including `alhaq.uk/amniquest/privacy`, `amnishield.com` / `AmniShield-site`, `AmniShield-Android`, `AmniShield-Extension`, `AmniShield-Desktop`, and `AmniBlur`) must explicitly reflect: (a) zero third-party ads or ad trackers, (b) optional first-party notices promoting Al-Haq Studio's own apps and services, (c) that **core functionality is free for all users**, and (d) that Cloud Sync and **Community Hub** access are gated under recurring subscription plans.
2. **Core Functionality Free for All Forever:**
   - 100% of core offline/local-first functionality remains free for all users in both `fdroid` and `play` builds: minimalist launcher, app blocker, unlimited local quests/habits and streaks, on-device SigLIP 2 zero-shot AI validation, SentencePiece tokenizer, local AES-256 encrypted backups, and automatic Storage Access Framework (SAF) folder backups.
3. **Recurring Subscriptions Only for Gated Cloud Features (Community Hub & Cloud Sync):**
   - Cloud infrastructure carries ongoing database, sync, push, and moderation costs.
   - Both **`AmniShield Pro`** and **`AmniQuest Cloud & Community`** are offered strictly as recurring monthly or yearly subscriptions. There is no lifetime purchase option for cloud-backed features.
   - **Community Hub & Cloud Sync Paywall Gate:** In AmniQuest, both **Cloud Backup/State Sync** and the **Community Hub** (Private Accountability Circles, Official Topic Circles, check-in sharing, and preset nudges) require an active `amniquest_cloud` entitlement, verified server-side via `public.user_entitlements` (with `Explore` preview/read-only paywall upsell when unsubscribed).
4. **Single Account, Strict Per-App Isolation & Cross-Channel Auto-Recognition:**
   - Users share a single Al-Haq Studio Supabase identity across AmniShield and AmniQuest, while paid entitlements are strictly isolated per `product_key`.
   - Subscribing to `AmniQuest Cloud & Community` does NOT unlock `AmniShield Pro`, and subscribing to `AmniShield Pro` does NOT unlock `AmniQuest Cloud & Community`.
   - **Automatic Cross-Channel Recognition:** If a signed-in user already holds an active `amniquest_cloud` entitlement via **Stripe** (F-Droid / Web), **Google Play** (`play` flavor), or a manual server grant, both `fdroid` and `play` builds automatically detect the server entitlement on sign-in, unlock Cloud Sync and Community Hub features, and hide the paywall so the user never pays twice.
5. **100% F-Droid FOSS Compliance & Google Play Policy Compliance:**
   - **`fdroid` flavor:** Zero Google Mobile Services (`play-services-*`), zero Google Play Billing, zero Firebase/Crashlytics. Launches external Stripe Checkout in the user's browser, auto-syncs entitlements when signed in, and supports offline NIST P-256 ECDSA keys (`amniquest://activate?key=...`).
   - **`play` flavor:** Uses Google Play Billing Library strictly for in-app purchases and subscriptions (never links out to external Stripe checkout inside the `play` binary, in full compliance with Google Play's Payments Policy), while automatically honoring existing Stripe/server entitlements fetched from Supabase on sign-in.

---

## 2. Verified Live Audit Baseline (`2026-12-14`)

### 2.1 Connected Stripe Accounts & Product Inventory

| Stripe Account / Context | `stripe_context` | Mode | Verified Products, Prices & Subscribers | Recommended Action |
| :--- | :--- | :--- | :--- | :--- |
| **Al-Haq Studio (Sandbox)** | `acct_1U1513KDfXKaRnaf` | Sandbox (`livemode: false`) | `AmnShield Pro` (`prod_V1dPxNI7fwrIkn`): `$4.99/month` (`price_1U1a8VKDfXKaRnafSdKBFGJ0`), `$39.99/year` (`price_1U1a8bKDfXKaRnaf3ST2XD55`).<br>`AmniQuest Cloud & Community` (`prod_Vo8pO4TPMiBvG4`): `$2.99/month` (`price_1UmWaLKDfXKaRnafewLpcYEX`), `$24.99/year` (`price_1UmWaLKDfXKaRnafvDFZOWG2`).<br>Webhook `we_1U1XU3KDfXKaRnafxuTSYSKd` -> `https://jrgpmcomvibgklmvnxud.supabase.co/functions/v1/stripe-webhook` (`checkout.session.completed`, `customer.subscription.created`, `customer.subscription.updated`, `customer.subscription.deleted`). | Primary staging environment for Phases 1-2. Expand webhook events to include `invoice.paid` and `invoice.payment_failed`. |
| **Al-Haq Studio (Test Mode)** | `acct_1U14yUGZI6Bnx1FE` | Test (`livemode: false`) | `0` products. | Keep inactive; use Studio Sandbox (`acct_1U1513KDfXKaRnaf`). |
| **Al-Haq Studio (Live)** | `acct_1U14yUGZI6Bnx1FE` | Live (`livemode: true`) | `AmnShield-Lifetime` (`prod_V2yGRCpL8oPS4w`, default price `price_1U2sJzGZI6Bnx1FEWya9J2ss`), `0` active subscriptions, `0` webhook endpoints. | Phase 5 target: copy verified recurring `AmnShield Pro` & `AmniQuest Cloud & Community` from Sandbox and register Live webhook. |
| **Al-Haq Initiative** | `acct_1RjTnKK0TOZlndZu` | Live (`livemode: true`) | `Al-Haq Initiative` (`prod_SkirFEtp1BsnU1`, `price_1RpDQ7K0TOZlndZuXYmb4Kod`) -- Sadaqah Jariyah donation for Alhaq Digital Services / Tilawah AI. | Separate non-profit/donation account; leave untouched or manage separately from Studio SaaS. |
| **Al-Haq Initiative (Duplicate)** | `acct_1U40FHJJyubgtvTV` | Live (`livemode: true`) | `0` products. Unused empty duplicate. | Close manually in Stripe Dashboard (`Settings -> Account details -> Close account`). |
| **alhaq-initiative.org** | `acct_1U3NX7LuT2hxaqQu` | Live (`livemode: true`) | 4 legacy supporter tiers (`GBP 50/yr`, `GBP 5/mo`, `$80/yr`, `$8/mo`), `0` active subscriptions. | Retire/archive after `AmnShield Pro` recurring tiers are copied to `Al-Haq Studio` Live in Phase 5. |

### 2.2 Critical Gaps Discovered in Live Supabase & App Code

1. **`[CRITICAL]` Single-App Entitlement Coupling:**
   - `public.profiles` stores only one `is_premium` boolean and one `license_key` text column.
   - Live Edge Functions `stripe-checkout` (v9), `stripe-webhook` (v9), and `generate-license` (v3) hardcode **AmniShield Pro** (plus an `$89.99` lifetime fallback and `amnishield://activate?key=...` deep links).
   - Purchasing `AmniQuest Cloud & Community` today would flip `public.profiles.is_premium = true` and mint a key that unlocks `AmniShield Pro` instead.
2. **`[CRITICAL]` Unscoped Offline ECDSA P-256 License Keys:**
   - `core/src/main/java/com/alhaq/amniquest/core/licensing/LicensePayload.kt` defines `{ email, type, expires, user_id, version }` with no `app` or `product` claim.
   - Because AmniQuest (`LicenseValidator.kt`) and AmniShield share the same version-1 NIST P-256 public key (`MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...`), a key minted for one app passes verification in the other.
3. **`[CRITICAL]` Incomplete Stripe Webhook Lifecycle & Metadata Propagation:**
   - Sandbox webhook endpoint `we_1U1XU3KDfXKaRnafxuTSYSKd` listens for `customer.subscription.deleted`, but `stripe-webhook` ignores cancellations, `invoice.payment_failed`, and `invoice.paid` renewals -- subscriptions are never revoked or auto-renewed.
   - `stripe-checkout` writes metadata only on the Checkout Session (`metadata`), omitting `subscription_data.metadata`, so `Subscription` and `Invoice` webhook objects lack `user_id` and `product_key`. It also passes `customer_email` without reusing `public.profiles.stripe_customer_id`, creating duplicate Stripe Customers per purchase.
   - Per official Supabase Edge Function Stripe docs, `stripe.webhooks.constructEventAsync` in Deno should explicitly pass `Stripe.createSubtleCryptoProvider()`, and webhook handlers should re-fetch the latest `Subscription` from Stripe rather than trusting event arrival order.
4. **`[CRITICAL]` Client-Writable Supporter Flag & Direct Profile Reliance:**
   - `FdroidBillingManager.kt` and `PlayBillingManager.kt` persist `isSupporter` and `offlineLicenseKey` inside `amniquest.profiles.customization_info`, which authenticated users can update directly under RLS (`Users can update own amniquest profile`). Cloud Sync and Community Hub cannot trust client-writable profile JSON for authorization.
5. **`[HIGH]` Missing Active-Subscription Guard in `delete-account`:**
   - `delete-account` (v1) deletes rows across `sync_records`, `vault`, `policies`, `devices`, `license_activations`, `community_access_requests`, `profiles`, and `auth.users` without checking whether the user holds an active paid subscription on any product.
6. **`[HIGH]` Outdated AmniQuest Billing UI & Play Product IDs:**
   - `PlayBillingManager.kt` and `StoreScreen.kt` still reference legacy prices/SKUs (`"Monthly ($4.99)"`, `"Lifetime ($19.99)"`, `amniquest_lifetime_founder`, `amniquest_monthly_supporter`, `amniquest_annual_supporter`), while `FdroidBillingManager.kt` only opens `https://alhaq.uk/amniquest`.
7. **`[INFO]` Supabase Security Advisor Hygiene:**
   - Live Supabase `get_advisors(security)` flags `auth_leaked_password_protection` (HaveIBeenPwned check disabled in Supabase Auth) and 21 `SECURITY DEFINER` RPCs executable by `authenticated`. Auth leaked-password protection should be enabled alongside Phase 1/2 rollout.

---

## 3. Canonical Multi-App Database Schema (`jrgpmcomvibgklmvnxud`)

All entitlement tables stay **server-write-only** (`service_role` only for `INSERT`/`UPDATE`/`DELETE`), adhering to `supabase-postgres-best-practices` (`security-`, `schema-`, `query-`).

### 3.1 `public.billing_products` (Server Catalog & Price Allowlist)

Maps internal canonical `product_key` identifiers to Stripe Sandbox/Live IDs and Google Play subscription product IDs. Adding new apps or bundles later only requires inserting a row here -- no webhook rewrite needed.

```sql
CREATE TABLE IF NOT EXISTS public.billing_products (
  product_key text PRIMARY KEY CHECK (product_key ~ '^[a-z0-9_]+$'),
  display_name text NOT NULL,
  app_id text NOT NULL, -- 'amnishield' | 'amniquest' | 'ecosystem'
  stripe_product_id_sandbox text UNIQUE,
  stripe_product_id_live text UNIQUE,
  stripe_monthly_price_id_sandbox text UNIQUE,
  stripe_yearly_price_id_sandbox text UNIQUE,
  stripe_monthly_price_id_live text UNIQUE,
  stripe_yearly_price_id_live text UNIQUE,
  play_monthly_product_id text UNIQUE,
  play_yearly_product_id text UNIQUE,
  deep_link_scheme text NOT NULL, -- 'amnishield' | 'amniquest'
  features text[] NOT NULL DEFAULT '{}',
  is_recurring_only boolean NOT NULL DEFAULT true,
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

ALTER TABLE public.billing_products ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.billing_products FROM anon, authenticated;
GRANT SELECT ON public.billing_products TO authenticated;

CREATE POLICY "Authenticated users read active billing products"
  ON public.billing_products
  FOR SELECT
  TO authenticated
  USING (is_active = true);
```

**Initial Seed Mapping:**
- `amnishield_pro`: `app_id = 'amnishield'`, `deep_link_scheme = 'amnishield'`, Sandbox `prod_V1dPxNI7fwrIkn` (`price_1U1a8VKDfXKaRnafSdKBFGJ0`, `price_1U1a8bKDfXKaRnaf3ST2XD55`), `features = {'policy_sync', 'managed_devices', 'per_device_pins', 'multi_device_10'}`.
- `amniquest_cloud`: `app_id = 'amniquest'`, `deep_link_scheme = 'amniquest'`, Sandbox `prod_Vo8pO4TPMiBvG4` (`price_1UmWaLKDfXKaRnafewLpcYEX`, `price_1UmWaLKDfXKaRnafvDFZOWG2`), Play SKUs (`amniquest_cloud_monthly`, `amniquest_cloud_yearly`), `features = {'cloud_backup_sync', 'community_hub_circles', 'circle_nudges', 'quest_recommendations'}`.

### 3.2 `public.user_entitlements` (Single Authoritative Entitlement Table)

Stores active, trialing, past-due, and canceled subscriptions across **Stripe**, **Google Play**, and **manual/comp grants**, isolated strictly per `(user_id, product_key)`.

```sql
CREATE TABLE IF NOT EXISTS public.user_entitlements (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  product_key text NOT NULL REFERENCES public.billing_products(product_key) ON UPDATE CASCADE,
  status text NOT NULL CHECK (status IN ('active', 'trialing', 'past_due', 'canceled', 'expired')),
  source text NOT NULL CHECK (source IN ('stripe', 'google_play', 'manual_grant', 'ecdsa_legacy')),
  provider_customer_id text,
  provider_subscription_id text,
  provider_product_id text,
  provider_price_id text,
  provider_purchase_token text,
  current_period_end timestamptz,
  cancel_at_period_end boolean NOT NULL DEFAULT false,
  license_key text,
  updated_at timestamptz NOT NULL DEFAULT now(),
  created_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT user_entitlements_user_product_unique UNIQUE (user_id, product_key)
);

CREATE INDEX IF NOT EXISTS idx_user_entitlements_sub_id
  ON public.user_entitlements (provider_subscription_id)
  WHERE provider_subscription_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_user_entitlements_cust_id
  ON public.user_entitlements (provider_customer_id)
  WHERE provider_customer_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_user_entitlements_play_token
  ON public.user_entitlements (provider_purchase_token)
  WHERE provider_purchase_token IS NOT NULL;

ALTER TABLE public.user_entitlements ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.user_entitlements FROM anon, authenticated;
GRANT SELECT ON public.user_entitlements TO authenticated;

CREATE POLICY "Users read own entitlements"
  ON public.user_entitlements
  FOR SELECT
  TO authenticated
  USING ((select auth.uid()) = user_id);
```

### 3.3 Server-Side Enforcement & Backward Compatibility

1. **Private Helper Function (`amniquest_private.has_cloud_entitlement`):**
   - `SECURITY DEFINER`, owned in non-exposed `amniquest_private` schema (`SET search_path = ''`, revoked from `PUBLIC` / `anon`).
   - Returns `true` when `public.user_entitlements` contains a row with `user_id = p_user_id`, `product_key = 'amniquest_cloud'`, and `status IN ('active', 'trialing')` (or `status = 'past_due'` within a 3-day billing retry grace window past `current_period_end`).
   - Used by future Community Hub write RPCs (`create_accountability_group`, `send_preset_nudge`, `recommend_quest_to_group`, cloud sync triggers) during enforcement rollout so client tampering cannot bypass cloud limits.
2. **Zero-Regression Mirroring for `AmniShield Pro`:**
   - `stripe-webhook` and `generate-license` continue updating `public.profiles.is_premium`, `public.profiles.license_key`, and `public.license_activations` **ONLY when `product_key = 'amnishield_pro'`**.
   - AmniQuest purchases never touch `public.profiles.is_premium`.
3. **Future Supabase Separation Compatibility (`v0.4.0`):**
   - As documented in [SUPABASE_PROJECT_SEPARATION_PLAN.md](SUPABASE_PROJECT_SEPARATION_PLAN.md), `public.user_entitlements` and billing Edge Functions remain in the central **Al-Haq Studio Auth & Billing** project.
   - When AmniQuest migrates `amniquest.*` tables to a dedicated project later, the central project stamps `app_metadata.entitlements` (or exposes an `entitlement-token` claim synced via Auth Hook / JWT) so the split AmniQuest database verifies entitlements offline via asymmetric `ES256` JWT claims without calling billing directly.

---

## 4. Stripe & Supabase Edge Functions Specification

### 4.1 `stripe-checkout` (Updated Checkout Creation & Verification)

- **Allowlisted Pricing Only:** Accept `product_key` (`'amnishield_pro' | 'amniquest_cloud'`) and `interval` (`'month' | 'year'`), or a `priceId` matched strictly against `public.billing_products`. Remove the hardcoded `$89.99` lifetime fallback for cloud products.
- **Single Stripe Customer per User:**
  1. Require authenticated Supabase user JWT (`resolveAuthenticatedUser(req)`) for new AmniQuest Cloud checkouts so purchases are always bound to a `user_id` before payment.
  2. Read `public.profiles.stripe_customer_id`; if null, create a Stripe Customer with `email` and `metadata: { user_id }` and persist `stripe_customer_id` atomically via `service_role`.
  3. Pass `customer: stripeCustomerId` (never duplicate customers via raw `customer_email`).
- **Dual Metadata Placement (Stripe Official Best Practice):**
  - Populate both Checkout Session `metadata: { user_id, product_key, interval }` AND `subscription_data.metadata: { user_id, product_key, interval }` so `customer.subscription.*` and `invoice.*` events carry the exact target user and product even if `checkout.session.completed` arrives late or out of order.
- **App-Specific Redirect URLs:**
  - `amniquest_cloud`: `success_url` / `cancel_url` route back cleanly to web confirmation + `amniquest://activate?session_id={CHECKOUT_SESSION_ID}`.
  - `verify_session`: Validates `caller.id` owns `session.metadata.user_id` (or matching email), reads the purchased `line_items` -> Stripe `product` ID -> `product_key` from `public.billing_products`, upserts `public.user_entitlements`, and returns the product-scoped ECDSA license key.

### 4.2 `stripe-webhook` (Authoritative Event Reconciliation)

- **Cryptographic Verification (Official Supabase + Stripe Deno Guide):**
  - Use `Stripe.createSubtleCryptoProvider()` with `stripe.webhooks.constructEventAsync(rawBody, signature, STRIPE_WEBHOOK_SECRET)` on the unmodified `req.text()` body.
  - Keep `verify_jwt = false` on `stripe-webhook` ONLY.
  - Retain idempotency deduplication in `public.stripe_webhook_events` (note: check `res.ok` / `409`, failing closed cleanly on unexpected DB write errors).
- **Authoritative State Fetching (Eliminating Out-of-Order Races):**
  - Configure webhook endpoint (`we_...`) to subscribe to:
    - `checkout.session.completed`
    - `invoice.paid`
    - `invoice.payment_failed`
    - `customer.subscription.created`
    - `customer.subscription.updated`
    - `customer.subscription.deleted`
    - *(Optional if using Stripe Entitlements Features later)* `entitlements.active_entitlement_summary.updated`
  - Rather than guessing state from webhook arrival order, retrieve the authoritative Stripe `Subscription` object (`stripe.subscriptions.retrieve(subscriptionId)`), inspect `subscription.items.data[0].price.product`, and map that Stripe `product_id` via `public.billing_products` to `product_key`.
- **Resolving `user_id`:**
  1. `subscription.metadata.user_id` -> 2. `public.profiles` by `stripe_customer_id` -> 3. Customer email lookup in `public.profiles` (only when `customer.email` is present and verified).
- **Lifecycle Actions:**
  - **`active` / `trialing` (`checkout.session.completed`, `invoice.paid`, `customer.subscription.updated`):** Upsert `public.user_entitlements(user_id, product_key)` with `status`, `current_period_end`, `cancel_at_period_end`, and mint a fresh product-scoped ECDSA key expiring `current_period_end + 5 days` (grace buffer for offline F-Droid renewal latency). Send Resend confirmation email tailored to the product (`AmniQuest Cloud & Community` with `amniquest://activate?key=...`, or `AmniShield Pro` with `amnishield://activate?key=...`).
  - **`past_due` (`invoice.payment_failed`, `customer.subscription.updated`):** Update `status = 'past_due'` on that `(user_id, product_key)` row only; allow a 3-day read/grace period while Stripe retries payment.
  - **`canceled` / `unpaid` (`customer.subscription.deleted`):** Update `status = 'canceled'` and `license_key = NULL` for that `(user_id, product_key)` row without affecting any other app subscription owned by the same user. Mirror `public.profiles.is_premium = false` ONLY if `product_key = 'amnishield_pro'` and the user holds no lifetime grant.

### 4.3 `generate-license` (Product-Scoped ECDSA P-256 Minting)

- Accept `product_key` (defaulting to `'amnishield_pro'` for legacy AmniShield callers).
- For user JWT callers (non-service-role): verify `public.user_entitlements` has `status IN ('active', 'trialing')` for that exact `(targetUserId, product_key)` (fallback to `public.profiles.is_premium = true` only for legacy `'amnishield_pro'`).
- Mint NIST P-256 ECDSA payload scoped explicitly to the product:
  ```json
  {
    "email": "user@example.com",
    "user_id": "uuid",
    "app": "amniquest_cloud",
    "type": "premium",
    "expires": 1799999999000,
    "version": 1
  }
  ```
- Persist the newly minted key to `public.user_entitlements.license_key` (and only to `public.profiles.license_key` if `product_key === 'amnishield_pro'`).

### 4.4 `verify-google-play` & RTDN Webhook (Play Flavor Server Bridge)

- Authenticated Edge Function `verify-google-play` (`verify_jwt = true`):
  - Accepts Google Play `purchaseToken` and `productId` (`amniquest_cloud_monthly` or `amniquest_cloud_yearly`).
  - Validates the purchase server-side against the Google Play Developer API (`purchases.subscriptionsv2.get`) using a dedicated service account credential stored in Supabase Secrets.
  - Binds the `obfuscatedExternalAccountId` (hashed `auth.uid()`) to prevent token replay across different Al-Haq Studio accounts.
  - Upserts `public.user_entitlements(user_id, 'amniquest_cloud', source = 'google_play', status, current_period_end, provider_purchase_token)` and returns the minted `amniquest_cloud` ECDSA key.
- Real-Time Developer Notifications (`google-play-rtdn`, `verify_jwt = false` + Pub/Sub OIDC bearer check):
  - Handles Play renewals (`SUBSCRIPTION_RENEWED`), grace periods (`SUBSCRIPTION_IN_GRACE_PERIOD`), cancellations (`SUBSCRIPTION_CANCELED`), and expirations (`SUBSCRIPTION_EXPIRED`) so Play and F-Droid devices stay synchronized automatically.

### 4.5 `stripe-portal` (Self-Serve Subscription Management for F-Droid / Web)

- Authenticated Edge Function (`verify_jwt = true`):
  - Looks up `public.profiles.stripe_customer_id` for the caller.
  - Creates a `stripe.billingPortal.sessions.create({ customer, return_url })` so Stripe subscribers can switch monthly/yearly, update cards, or cancel at period end directly from their browser, unlocking account deletion after cancellation completes.

### 4.6 `delete-account` (Paid-Subscription Deletion Guard)

- Enforce the Al-Haq Ecosystem Paid-Subscription Guard before purging any data or deleting `auth.users`:
  - Query `public.user_entitlements` where `user_id = caller.id` AND `status IN ('active', 'trialing', 'past_due')` AND `cancel_at_period_end = false`.
  - If any active paid subscription exists (on either AmniShield or AmniQuest), reject with **HTTP `409 Conflict`** listing which product subscription must be canceled first (via Stripe Customer Portal or Google Play Subscriptions).
  - Note: Keep AmniQuest's local `"Delete My AmniQuest Data"` (`amniquest.delete_my_amniquest_data()`) completely separate from global ecosystem deletion per `docs/COMMUNITY_HUB_PLAN.md` Section 9.

### 4.7 Web Storefront (`https://alhaq.uk/amniquest`) & Ecosystem Privacy Policy Updates

1. **Where AmniQuest Subscriptions Are Sold on the Web (`F-Droid & Direct Web Only`):**
   - **Primary Storefront URL:** **`https://alhaq.uk/amniquest`** (specifically `#pricing` / `/amniquest/cloud`, hosted under `AmniShield-site` alongside `alhaq.uk/amniquest/privacy`, `terms`, `delete-account`, and `child-safety`, which `PrivacyPolicyActivity.kt`, `TermsScreen.kt`, and `FdroidBillingManager.kt` already reference). This web checkout is **exclusively for F-Droid and direct Web users** -- NOT for Google Play builds (`play` uses Google Play Billing natively inside the Play Store).
   - **Why `alhaq.uk/amniquest` instead of `amnishield.com`:** `amnishield.com` stays dedicated to **AmniShield Pro** (with optional first-party ecosystem showcase cards linking to `alhaq.uk/amniquest`), while `alhaq.uk/amniquest` keeps AmniQuest's billing, legal pages, and future standalone separation cleanly branded under Al-Haq Studio (`alhaq.uk`).
   - **Checkout & Activation Flow:** F-Droid/Web visitors sign in with their Al-Haq Studio account on `alhaq.uk/amniquest`, select Monthly (`$2.99/mo`) or Yearly (`$24.99/yr`), complete Stripe Checkout (`stripe-checkout` with `product_key = 'amniquest_cloud'`), and land on `https://alhaq.uk/amniquest/activate?session_id={CHECKOUT_SESSION_ID}` which displays the `amniquest://activate?key=...` one-tap button alongside auto-sync status.
   - **Play Store Separation:** The Google `play` Android binary handles all purchases exclusively through Google Play Billing (`amniquest_cloud_monthly` / `amniquest_cloud_yearly`) and never displays external `alhaq.uk/amniquest` or Stripe purchase links, while still automatically honoring accounts already licensed via `alhaq.uk/amniquest`.

2. **Ecosystem-Wide Privacy Policy Synchronization Checklist:**
   All privacy policies across the Al-Haq Studio repositories must be updated to include the same unified four commitments:
   - **Zero Third-Party Ads:** No Google Ads, AdMob, third-party ad networks, or behavioral advertising SDKs/trackers in any app or flavor.
   - **First-Party Ecosystem Promotion Only:** Al-Haq Studio may highlight or recommend its own first-party apps and services (AmniShield, AmniQuest, AmniBlur, AmniGuard) inside our apps/sites without external ad tracking.
   - **Core Functionality Free for All:** Core app functionality remains 100% free and accessible without payment.
   - **Recurring Cloud Tiers & Gated Features:** Paid subscriptions exist solely as recurring plans to sustain cloud infrastructure (`AmniQuest Cloud & Community` gates Cloud Sync and the Community Hub; `AmniShield Pro` gates Managed Policy Sync/Console features).
   - **Target Repositories Requiring Policy Sync (outside this `d:\Dev\amniquest` workspace):**
     - `D:\Dev\amnishield-site` (canonical live `alhaq.uk/amniquest/privacy` and `amnishield.com` privacy pages)
     - `D:\Dev\amnishield-android` (in-app privacy disclosures)
     - `D:\Dev\amnishield-extension` (store & extension privacy disclosure)
     - `D:\Dev\amnishield-desktop` (desktop privacy policy)
     - `D:\Dev\amniblur-extention` (store & extension privacy disclosure)

---

## 5. F-Droid vs Google Play Client Integration & Compliance

### 5.1 Distribution Flavor Behavior Matrix

| Requirement | `fdroid` Build (FOSS Compliant) | `play` Build (Play Store Policy Compliant) |
| :--- | :--- | :--- |
| **GMS / Play Billing Dependencies** | None (`0` Google Play Billing / Firebase / GMS libs). | Google Play Billing Library v7+ (`PlayBillingManager.kt`). |
| **Purchasing New Subscription In-App** | Opens external system browser to `stripe-checkout` URL (`$2.99/mo` or `$24.99/yr` in Studio Sandbox/Live). | Launches native Google Play Billing flow (`amniquest_cloud_monthly` or `amniquest_cloud_yearly`). **Never** links out to Stripe from inside the `play` binary. |
| **Already Licensed via Other Channel** | Signed-in user queries `public.user_entitlements` -> automatically licensed without re-buying. | Signed-in user queries `public.user_entitlements` -> if Stripe/manual grant is active, automatically licensed and hides Play paywall. |
| **Offline Activation Fallback** | Deep-link `amniquest://activate?key={KEY}` or paste ECDSA key -> verified offline via `LicenseValidator` (`expectedApp = "amniquest_cloud"`). | Same offline `LicenseValidator` cache verification so signed-in Play subscribers keep working smoothly offline. |
| **Offline Local Features (`MODE_STANDALONE`)** | 100% free forever; 0 background network calls. | 100% free forever; 0 background network calls when local/offline mode is chosen. |

### 5.2 AmniQuest Client Updates Needed in Phase 3

Following the **Single-Source ViewModel Rule** (all shared logic/ViewModels in `app/src/main/`, thin flavor bridges only in `src/fdroid/` and `src/play/`):

1. **`LicensePayload.kt` & `LicenseValidator.kt` (`:core`):**
   - Add `val app: String? = null` to `LicensePayload`.
   - Add `expectedApp: String? = null` to `LicenseValidator.verifyLicense(licenseString, keyring, expectedApp)`.
   - Compatibility rule: if `expectedApp != null` and `payload.app != null`, require `payload.app == expectedApp`. If `payload.app == null` (legacy v1 keys), accept ONLY when `expectedApp == null` or `expectedApp == "amnishield_pro"` -- never accept unscoped legacy keys for `"amniquest_cloud"`.
2. **Server-Backed `EntitlementRepository` (`app/src/main/`):**
   - Expose unified `hasCloudEntitlement: StateFlow<Boolean>` (`product_key = "amniquest_cloud"`), combining:
     1. Authenticated Supabase query against `public.user_entitlements` (cached securely in encrypted local preferences with server `current_period_end`),
     2. Locally verified Google Play `SUBS` state in `play`, and
     3. Locally cached verified ECDSA `amniquest_cloud` license key.
   - Stop trusting user-writable `amniquest.profiles.customization_info.isSupporter` to authorize Cloud Sync or Community Hub access. (Any existing test/legacy user who already holds an `isSupporter` cosmetic unlock keeps local cosmetics without breaking backward compatibility.)
3. **Update `BillingManager.kt`, `FdroidBillingManager.kt`, `PlayBillingManager.kt`, and `StoreScreen.kt`:**
   - Remove `"Lifetime ($19.99)"` (`amniquest_lifetime_founder`) and `"$4.99"` monthly copy from `StoreScreen.kt` and `PlayBillingManager.kt`; replace with **`AmniQuest Cloud & Community`** recurring plans (`$2.99/month`, `$24.99/year`).
   - Update `FdroidBillingManager` to invoke `stripe-checkout` via `SupabaseManager` for authenticated users (and fall back cleanly with clear sign-in prompt if signed out / offline mode) + provide a "Manage Subscription" (`stripe-portal`) action when already subscribed via Stripe.
   - Add `amniquest://activate` deep-link handling alongside existing `MainActivity` deep-link routing so emailed activation links activate with one tap.
4. **Community Hub Paywall, Graceful Gating & Zero Data Loss on Lapse:**
   - Unsubscribed or offline users retain 100% access to all core local features (launcher, app blocker, habits/quests, streaks, on-device SigLIP 2 AI, custom themes, and local/SAF folder backups).
   - Both **Cloud Backup/State Sync** and **Community Hub** features (Private Accountability Circles, Official Topic Circles, check-in sharing, and preset nudges) are gated behind an active `amniquest_cloud` entitlement (verified server-side in Supabase RPCs and reflected in `CommunityHubScreen` / `SettingsScreen`).
   - If a subscription lapses, never delete local Room data or cloud backup history; disable new cloud sync writes and Community Hub participation while preserving read/local-export recovery and instant re-subscribe reactivation.

---

## 6. Phased Rollout & Verification Checklist

| Phase | Scope | Acceptance & Verification Gate |
| :--- | :--- | :--- |
| **Phase 1: Supabase Entitlements Schema [COMPLETED]** | Applied [20261214030000_multi_app_billing_entitlements.sql](../supabase/migrations/20261214030000_multi_app_billing_entitlements.sql) creating `public.billing_products` (with Sandbox IDs seeded), `public.user_entitlements`, RLS policies, indexes, `amnishield_pro` backfill (2 rows), and `amniquest_private.has_cloud_entitlement(uuid)`. *(Note: still enable Leaked Password Protection in Supabase Auth Dashboard.)* | Verified live: `billing_products` has 2 rows (`amniquest_cloud`, `amnishield_pro`); `user_entitlements` has 2 `amnishield_pro` rows; `relrowsecurity = true` with `auth_select = true` and `auth_insert`/`update`/`delete` + `anon_select` = `false`; `has_cloud_entitlement` returns `false` for AmniShield-only users and `EXECUTE` revoked from clients; `supabase get_advisors(security)` returned zero new warnings. |
| **Phase 2: Sandbox Edge Functions & Webhook [COMPLETED]** | Deployed multi-product `stripe-checkout` (v10), `stripe-webhook` (v10), `generate-license` (v4), `delete-account` (v2, 409 active-sub guard), and new `stripe-portal` (v1) on `jrgpmcomvibgklmvnxud`. Updated Sandbox webhook `we_1U1XU3KDfXKaRnafxuTSYSKd` (all 6 events) and created default Billing Portal `bpc_1UmXEXKDfXKaRnafnWFPJAjw` on `acct_1U1513KDfXKaRnaf`. *(Sandbox checkout test-card E2E smoke test ready to run alongside Phase 3 client wiring.)* | Verified live: `list_edge_functions` confirms all 5 functions `ACTIVE` with expected `verify_jwt` (`false`, `false`, `true`, `true`, `true`); `GetWebhookEndpoints` & `GetBillingPortalConfigurations` confirm 6 events and `is_default = true` active portal config. |
| **Phase 3: AmniQuest App Integration [COMPLETED]** | Updated `LicensePayload` / `LicenseValidator` (`:core`), added `BillingProducts`, `EntitlementModels`, `EntitlementRepository`, and `EntitlementModule` (`app/src/main/`), updated `BillingManager`, `FdroidBillingManager`, `PlayBillingManager`, `StoreScreen`, `SettingsViewModel`/`SettingsScreen`, `CommunityHubViewModel`/`CommunityHubScreen`, `MainActivity`, and `AndroidManifest.xml` (`amniquest://activate`), plus expanded `FdroidBillingManagerTest` & `LicenseValidatorTest`. | Verified: `:core:testDebugUnitTest`, `:app:testFdroidDebugUnitTest`, and `:app:testPlayDebugUnitTest` passed cleanly; pure ASCII (zero emojis), zero GMS/Play Billing/Firebase in `src/fdroid/`, zero Stripe links in `src/play/`, and all ViewModels in `app/src/main/`. |
| **Phase 4: Google Play Console & RTDN [DEPLOYED - PLAY CONSOLE CREDENTIALS PENDING]** | Deployed `verify-google-play` (v1, `verify_jwt: true`) and `google-play-rtdn` (v2, `verify_jwt: false` + shared secret/Google OIDC check) on `jrgpmcomvibgklmvnxud`; wired `verifyGooglePlayPurchase` in `EntitlementModels`, `EntitlementRepository`, and `PlayBillingManager` with `PlayEntitlementSyncTest` coverage. Remaining manual console steps listed in Section 7 below. | Edge Functions `ACTIVE`; Kotlin client tests pass across `fdroid` and `play`. E2E Play verification gate passes once Play Console SKUs (`amniquest_cloud_monthly`, `amniquest_cloud_yearly`), `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`, and `GOOGLE_PLAY_RTDN_TOKEN` / `GOOGLE_PLAY_RTDN_AUDIENCE` are added. |
| **Phase 5: Go Live (Production Cutover)** | Close empty duplicate `acct_1U40FHJJyubgtvTV` in Dashboard; in `Al-Haq Studio` Sandbox, click **Copy to live mode** for `AmnShield Pro` and `AmniQuest Cloud & Community`; create Live webhook endpoint for `stripe-webhook`; update `public.billing_products` live IDs and live Supabase secrets; archive legacy `alhaq-initiative.org` tiers. | Verified live $0 / 100% coupon test checkout activates exact `product_key`, delivers `amniquest://activate` email, and revokes cleanly on cancel. |

---

## 7. Phase 4 Console & Secrets Setup Runbook (`jrgpmcomvibgklmvnxud`)

The Supabase Edge Functions (`verify-google-play` and `google-play-rtdn`) and the Android client bridge in `PlayBillingManager.kt` are live in code. Complete these three external console steps when ready to test Google Play Internal Testing:

1. **Google Cloud Console (`IAM & Admin` & `Pub/Sub`):**
   - Enable the **Google Play Android Developer API** (`androidpublisher.googleapis.com`).
   - Create a Service Account (for example, `amniquest-play-verifier@<project>.iam.gserviceaccount.com`) and download its JSON key.
   - Create Pub/Sub topic `amniquest-play-rtdn` and add a **Push** subscription pointing to:
     `https://jrgpmcomvibgklmvnxud.supabase.co/functions/v1/google-play-rtdn?token=<YOUR_RANDOM_RTDN_TOKEN>`
     (or enable Pub/Sub OIDC authentication and set `GOOGLE_PLAY_RTDN_AUDIENCE`).
2. **Google Play Console (`Monetize -> Subscriptions` & `Users and permissions`):**
   - Invite the Google Cloud Service Account email in **Users and permissions** with `View financial data, orders, and cancellation survey responses` (or Manage orders).
   - Under `com.alhaq.amniquest` -> **Monetize -> Subscriptions**, create two active recurring products:
     - `amniquest_cloud_monthly` -> base plan `$2.99/month`
     - `amniquest_cloud_yearly` -> base plan `$24.99/year`
   - Under **Monetization setup -> Real-time developer notifications**, connect the Pub/Sub topic `projects/<project>/topics/amniquest-play-rtdn` and click **Send test notification**.
3. **Supabase Dashboard (`Edge Functions -> Secrets` for `jrgpmcomvibgklmvnxud`):**
   - `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` -> full contents of the Google Cloud Service Account JSON key.
   - `GOOGLE_PLAY_RTDN_TOKEN` -> the random shared secret placed in `?token=...` on the Pub/Sub push URL (and/or `GOOGLE_PLAY_RTDN_AUDIENCE` for OIDC).
