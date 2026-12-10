-- ====================================================================
-- Amni Account Multi-App User Identification Registry
-- Migration: 20261210000000_amni_account_app_registry.sql
--
-- Purpose:
--   Allows administrators to see which Amni app(s) each user belongs to
--   or has signed into (AmniShield vs AmniQuest vs both) in both
--   Supabase Auth Users (raw_user_meta_data) and SQL Editor
--   (amniquest.user_app_directory), without exposing any cross-user
--   data to client roles (anon / authenticated).
-- ====================================================================

ALTER TABLE amniquest.profiles
    ADD COLUMN IF NOT EXISTS app_version TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS app_flavor TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW();

CREATE OR REPLACE VIEW amniquest.user_app_directory
WITH (security_invoker = false) AS
WITH shield_devices AS (
    SELECT
        COALESCE(owner_id, user_id) AS uid,
        COUNT(*) AS device_count,
        MAX(COALESCE(last_heartbeat, last_seen, last_seen_at)) AS last_device_seen
    FROM public.devices
    WHERE COALESCE(owner_id, user_id) IS NOT NULL
    GROUP BY COALESCE(owner_id, user_id)
)
SELECT
    u.id AS user_id,
    u.email,
    u.created_at,
    u.last_sign_in_at,
    COALESCE(u.raw_user_meta_data ->> 'signup_app', '') AS signup_app,
    COALESCE(u.raw_user_meta_data ->> 'last_app', '') AS last_app,
    ARRAY_REMOVE(ARRAY[
        CASE
            WHEN pp.id IS NOT NULL
              OR COALESCE(sd.device_count, 0) > 0
              OR (u.raw_user_meta_data -> 'apps') ? 'amnishield'
            THEN 'amnishield'
        END,
        CASE
            WHEN ap.id IS NOT NULL
              OR (u.raw_user_meta_data -> 'apps') ? 'amniquest'
            THEN 'amniquest'
        END
    ], NULL) AS active_apps,
    (pp.id IS NOT NULL OR COALESCE(sd.device_count, 0) > 0) AS has_amnishield,
    COALESCE(sd.device_count, 0) AS amnishield_device_count,
    sd.last_device_seen AS amnishield_last_seen,
    (ap.id IS NOT NULL) AS has_amniquest,
    ap.username AS amniquest_username,
    ap.app_flavor AS amniquest_flavor,
    ap.app_version AS amniquest_version,
    ap.last_seen_at AS amniquest_last_seen
FROM auth.users u
LEFT JOIN public.profiles pp ON pp.id = u.id
LEFT JOIN shield_devices sd ON sd.uid = u.id
LEFT JOIN amniquest.profiles ap ON ap.id = u.id;

REVOKE ALL ON amniquest.user_app_directory FROM PUBLIC, anon, authenticated;
GRANT SELECT ON amniquest.user_app_directory TO service_role;
