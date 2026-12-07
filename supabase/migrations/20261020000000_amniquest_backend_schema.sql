-- ====================================================================
-- AmniQuest Isolated Schema Migration (Dedicated `amniquest` Schema)
-- Version: 2.0.0
-- Migration: 20261020000000_amniquest_backend_schema.sql
-- Platform: Supabase PostgreSQL 17 + Row Level Security (RLS)
--
-- Isolation Guarantees:
--   - Zero modifications to public.profiles, public.devices, public.vault,
--     public.sync_records, or any AmniShield table/trigger.
--   - Zero triggers added to auth.users (lazy profile upsert on sign-in).
--   - All user-owned tables reference auth.users(id) ON DELETE CASCADE so
--     AmniShield's delete-account Edge Function purges AmniQuest data cleanly.
-- ====================================================================

-- 1. Create dedicated schema & grant PostgREST role usage
CREATE SCHEMA IF NOT EXISTS amniquest;

REVOKE ALL ON SCHEMA amniquest FROM PUBLIC;
GRANT USAGE ON SCHEMA amniquest TO authenticated, service_role;

ALTER DEFAULT PRIVILEGES IN SCHEMA amniquest
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO authenticated, service_role;

-- 2. AmniQuest User Profiles (matches UserInfo.kt)
CREATE TABLE IF NOT EXISTS amniquest.profiles (
    id UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    username TEXT UNIQUE,
    full_name TEXT NOT NULL DEFAULT '',
    has_profile BOOLEAN NOT NULL DEFAULT FALSE,
    xp INT NOT NULL DEFAULT 0,
    coins INT NOT NULL DEFAULT 90,
    level INT NOT NULL DEFAULT 1,
    inventory JSONB NOT NULL DEFAULT '{"STREAK_FREEZER": 2}'::jsonb,
    customization_info JSONB NOT NULL DEFAULT '{}'::jsonb,
    achievements JSONB NOT NULL DEFAULT '["THE_EARLY_FEW"]'::jsonb,
    active_boosts JSONB NOT NULL DEFAULT '{}'::jsonb,
    last_updated BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    created_on TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    streak JSONB NOT NULL DEFAULT '{"currentStreak": 0, "longestStreak": 0, "lastCompletedDate": "0001-01-01", "streakFailureHistory": {}}'::jsonb,
    "blockedAndroidPackages" JSONB NOT NULL DEFAULT '[]'::jsonb,
    "unlockedAndroidPackages" JSONB NOT NULL DEFAULT '{}'::jsonb,
    fcm_tokens JSONB NOT NULL DEFAULT '[]'::jsonb
);

CREATE INDEX IF NOT EXISTS idx_amniquest_profiles_username_lower
    ON amniquest.profiles (lower(trim(username)));

ALTER TABLE amniquest.profiles ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own amniquest profile" ON amniquest.profiles;
CREATE POLICY "Users can view own amniquest profile" ON amniquest.profiles
    FOR SELECT TO authenticated
    USING ((select auth.uid()) = id);

DROP POLICY IF EXISTS "Users can insert own amniquest profile" ON amniquest.profiles;
CREATE POLICY "Users can insert own amniquest profile" ON amniquest.profiles
    FOR INSERT TO authenticated
    WITH CHECK ((select auth.uid()) = id);

DROP POLICY IF EXISTS "Users can update own amniquest profile" ON amniquest.profiles;
CREATE POLICY "Users can update own amniquest profile" ON amniquest.profiles
    FOR UPDATE TO authenticated
    USING ((select auth.uid()) = id)
    WITH CHECK ((select auth.uid()) = id);

DROP POLICY IF EXISTS "Users can delete own amniquest profile" ON amniquest.profiles;
CREATE POLICY "Users can delete own amniquest profile" ON amniquest.profiles
    FOR DELETE TO authenticated
    USING ((select auth.uid()) = id);

-- Safe username availability RPC (avoids exposing cross-user rows via SELECT RLS)
CREATE OR REPLACE FUNCTION amniquest.is_username_available(candidate TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    normalized TEXT := lower(trim(COALESCE(candidate, '')));
BEGIN
    IF caller_id IS NULL THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;
    IF normalized = '' THEN
        RETURN FALSE;
    END IF;
    RETURN NOT EXISTS (
        SELECT 1
        FROM amniquest.profiles p
        WHERE lower(trim(p.username)) = normalized
          AND p.id <> caller_id
    );
END;
$$;

REVOKE ALL ON FUNCTION amniquest.is_username_available(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.is_username_available(TEXT) TO authenticated, service_role;

-- 3. AmniQuest Quests (matches CommonQuestInfo.kt)
CREATE TABLE IF NOT EXISTS amniquest.quests (
    id TEXT PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL,
    reward INT NOT NULL DEFAULT 5,
    integration_id TEXT NOT NULL DEFAULT 'DEEP_FOCUS',
    selected_days JSONB NOT NULL DEFAULT '[]'::jsonb,
    auto_destruct TEXT NOT NULL DEFAULT '9999-12-31',
    time_range JSONB NOT NULL DEFAULT '[0, 24]'::jsonb,
    created_on TEXT NOT NULL,
    last_completed_on TEXT NOT NULL DEFAULT '0001-01-01',
    instructions TEXT NOT NULL DEFAULT '',
    quest_json TEXT NOT NULL DEFAULT '',
    is_destroyed BOOLEAN NOT NULL DEFAULT FALSE,
    last_updated BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    "isHardLock" BOOLEAN NOT NULL DEFAULT FALSE,
    "startMinuteOfDay" INT,
    "endMinuteOfDay" INT,
    "dailyWindowShiftMinutes" INT NOT NULL DEFAULT 0,
    "targetStartMinuteOfDay" INT,
    "blockScope" TEXT NOT NULL DEFAULT 'DISTRACTIONS_ONLY',
    "customBlockedPackages" JSONB NOT NULL DEFAULT '[]'::jsonb,
    "focusDurationMinutes" INT NOT NULL DEFAULT 0,
    "focusDailyDeltaMinutes" INT NOT NULL DEFAULT 0,
    "focusTargetMinutes" INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_amniquest_quests_user_id
    ON amniquest.quests (user_id);
CREATE INDEX IF NOT EXISTS idx_amniquest_quests_user_updated
    ON amniquest.quests (user_id, last_updated DESC);

ALTER TABLE amniquest.quests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can select own amniquest quests" ON amniquest.quests;
CREATE POLICY "Users can select own amniquest quests" ON amniquest.quests
    FOR SELECT TO authenticated
    USING ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can insert own amniquest quests" ON amniquest.quests;
CREATE POLICY "Users can insert own amniquest quests" ON amniquest.quests
    FOR INSERT TO authenticated
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can update own amniquest quests" ON amniquest.quests;
CREATE POLICY "Users can update own amniquest quests" ON amniquest.quests
    FOR UPDATE TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can delete own amniquest quests" ON amniquest.quests;
CREATE POLICY "Users can delete own amniquest quests" ON amniquest.quests
    FOR DELETE TO authenticated
    USING ((select auth.uid()) = user_id);

-- 4. AmniQuest Completion Stats (matches StatsInfo.kt)
CREATE TABLE IF NOT EXISTS amniquest.quest_stats (
    id TEXT PRIMARY KEY,
    quest_id TEXT NOT NULL,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_amniquest_quest_stats_user_date
    ON amniquest.quest_stats (user_id, date DESC);

ALTER TABLE amniquest.quest_stats ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can select own amniquest stats" ON amniquest.quest_stats;
CREATE POLICY "Users can select own amniquest stats" ON amniquest.quest_stats
    FOR SELECT TO authenticated
    USING ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can insert own amniquest stats" ON amniquest.quest_stats;
CREATE POLICY "Users can insert own amniquest stats" ON amniquest.quest_stats
    FOR INSERT TO authenticated
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can update own amniquest stats" ON amniquest.quest_stats;
CREATE POLICY "Users can update own amniquest stats" ON amniquest.quest_stats
    FOR UPDATE TO authenticated
    USING ((select auth.uid()) = user_id)
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can delete own amniquest stats" ON amniquest.quest_stats;
CREATE POLICY "Users can delete own amniquest stats" ON amniquest.quest_stats
    FOR DELETE TO authenticated
    USING ((select auth.uid()) = user_id);

-- 5. AmniQuest Opt-In AI Mismatch Feedback (matches AiMismatchReport)
CREATE TABLE IF NOT EXISTS amniquest.ai_feedback (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID REFERENCES auth.users(id) ON DELETE CASCADE,
    quest_title TEXT NOT NULL DEFAULT '',
    task_description TEXT NOT NULL DEFAULT '',
    required_features JSONB NOT NULL DEFAULT '[]'::jsonb,
    validation_engine TEXT NOT NULL DEFAULT 'local',
    model_id TEXT NOT NULL DEFAULT '',
    confidence_scores TEXT NOT NULL DEFAULT '',
    failure_reason TEXT NOT NULL DEFAULT '',
    user_note TEXT NOT NULL DEFAULT '',
    photo_attached BOOLEAN NOT NULL DEFAULT FALSE,
    photo_storage_path TEXT,
    device_model TEXT NOT NULL DEFAULT '',
    android_api_level INT NOT NULL DEFAULT 0,
    app_version TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_amniquest_ai_feedback_user_id
    ON amniquest.ai_feedback (user_id);

ALTER TABLE amniquest.ai_feedback ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can insert own amniquest ai feedback" ON amniquest.ai_feedback;
CREATE POLICY "Users can insert own amniquest ai feedback" ON amniquest.ai_feedback
    FOR INSERT TO authenticated
    WITH CHECK ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can view own amniquest ai feedback" ON amniquest.ai_feedback;
CREATE POLICY "Users can view own amniquest ai feedback" ON amniquest.ai_feedback
    FOR SELECT TO authenticated
    USING ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Users can delete own amniquest ai feedback" ON amniquest.ai_feedback;
CREATE POLICY "Users can delete own amniquest ai feedback" ON amniquest.ai_feedback
    FOR DELETE TO authenticated
    USING ((select auth.uid()) = user_id);

-- Explicit table grants for PostgREST Data API access
GRANT SELECT, INSERT, UPDATE, DELETE
    ON amniquest.profiles, amniquest.quests, amniquest.quest_stats, amniquest.ai_feedback
    TO authenticated, service_role;

-- 6. Dedicated Storage Buckets
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES
    ('amniquest-avatars', 'amniquest-avatars', TRUE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp']),
    ('amniquest-ai-feedback', 'amniquest-ai-feedback', FALSE, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO UPDATE SET
    public = EXCLUDED.public,
    file_size_limit = EXCLUDED.file_size_limit,
    allowed_mime_types = EXCLUDED.allowed_mime_types;

-- Storage RLS: amniquest-avatars (public read; owner SELECT/INSERT/UPDATE/DELETE for upsert)
DROP POLICY IF EXISTS "Public can view amniquest avatars" ON storage.objects;
CREATE POLICY "Public can view amniquest avatars" ON storage.objects
    FOR SELECT
    USING (bucket_id = 'amniquest-avatars');

DROP POLICY IF EXISTS "Users can upload own amniquest avatar" ON storage.objects;
CREATE POLICY "Users can upload own amniquest avatar" ON storage.objects
    FOR INSERT TO authenticated
    WITH CHECK (
        bucket_id = 'amniquest-avatars' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );

DROP POLICY IF EXISTS "Users can update own amniquest avatar" ON storage.objects;
CREATE POLICY "Users can update own amniquest avatar" ON storage.objects
    FOR UPDATE TO authenticated
    USING (
        bucket_id = 'amniquest-avatars' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    )
    WITH CHECK (
        bucket_id = 'amniquest-avatars' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );

DROP POLICY IF EXISTS "Users can delete own amniquest avatar" ON storage.objects;
CREATE POLICY "Users can delete own amniquest avatar" ON storage.objects
    FOR DELETE TO authenticated
    USING (
        bucket_id = 'amniquest-avatars' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );

-- Storage RLS: amniquest-ai-feedback (private bucket; owner-only access)
DROP POLICY IF EXISTS "Users can upload own amniquest feedback images" ON storage.objects;
CREATE POLICY "Users can upload own amniquest feedback images" ON storage.objects
    FOR INSERT TO authenticated
    WITH CHECK (
        bucket_id = 'amniquest-ai-feedback' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );

DROP POLICY IF EXISTS "Users can view own amniquest feedback images" ON storage.objects;
CREATE POLICY "Users can view own amniquest feedback images" ON storage.objects
    FOR SELECT TO authenticated
    USING (
        bucket_id = 'amniquest-ai-feedback' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );

DROP POLICY IF EXISTS "Users can delete own amniquest feedback images" ON storage.objects;
CREATE POLICY "Users can delete own amniquest feedback images" ON storage.objects
    FOR DELETE TO authenticated
    USING (
        bucket_id = 'amniquest-ai-feedback' AND
        (select auth.uid())::text = (storage.foldername(name))[1]
    );
