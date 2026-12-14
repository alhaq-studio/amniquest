-- ====================================================================
-- Phase 0 Security Hardening & AmniQuest-Only Data Deletion RPC
-- Migration: 20261213000000_phase0_security_and_amniquest_delete.sql
--
-- Hardens:
--   1. Moves trigger helper into non-exposed `amniquest_private` schema
--      (clears 0028 anon/authenticated SECURITY DEFINER advisor warning).
--   2. Prevents direct PostgREST PATCH bypass of `amniquest.profiles.username`
--      via `amniquest_private.protect_profile_columns()`.
--   3. Enforces non-anonymous JWT check & 30-day rename cooldown in
--      `amniquest.claim_username(text)` and `amniquest.is_username_available(text)`.
--   4. Adds `amniquest.delete_my_amniquest_data()` to purge ONLY AmniQuest
--      user data while preserving the global Al-Haq Studio / AmniShield account.
-- ====================================================================

CREATE SCHEMA IF NOT EXISTS amniquest_private;
REVOKE ALL ON SCHEMA amniquest_private FROM PUBLIC, anon, authenticated;
GRANT USAGE ON SCHEMA amniquest_private TO service_role;

-- 1. Move username history trigger function into non-exposed schema
CREATE OR REPLACE FUNCTION amniquest_private.log_username_change()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    old_norm TEXT := NULLIF(lower(trim(COALESCE(OLD.username, ''))), '');
    new_norm TEXT := NULLIF(lower(trim(COALESCE(NEW.username, ''))), '');
BEGIN
    IF new_norm IS NULL THEN
        RETURN NEW;
    END IF;

    IF TG_OP = 'INSERT' THEN
        INSERT INTO amniquest.username_history (user_id, old_username, new_username)
        VALUES (NEW.id, NULL, new_norm);
    ELSIF TG_OP = 'UPDATE' AND old_norm IS DISTINCT FROM new_norm THEN
        INSERT INTO amniquest.username_history (user_id, old_username, new_username)
        VALUES (NEW.id, old_norm, new_norm);
    END IF;

    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.log_username_change() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_amniquest_profiles_username_history ON amniquest.profiles;
CREATE TRIGGER trg_amniquest_profiles_username_history
    AFTER INSERT OR UPDATE OF username ON amniquest.profiles
    FOR EACH ROW
    EXECUTE FUNCTION amniquest_private.log_username_change();

DROP FUNCTION IF EXISTS amniquest.log_username_change();

-- 2. Protect `amniquest.profiles.username` from direct PostgREST PATCH bypasses
CREATE OR REPLACE FUNCTION amniquest_private.protect_profile_columns()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY INVOKER
SET search_path = ''
AS $$
DECLARE
    reserved TEXT[] := ARRAY['admin', 'support', 'amni', 'amniquest', 'amnishield', 'amniblur', 'system', 'root'];
    old_norm TEXT;
    new_norm TEXT;
BEGIN
    IF TG_OP = 'INSERT' THEN
        new_norm := NULLIF(lower(trim(COALESCE(NEW.username, ''))), '');
        IF new_norm IS NOT NULL THEN
            IF new_norm !~ '^[a-z0-9_]{3,24}$' THEN
                RAISE EXCEPTION 'Username must be 3 to 24 characters using letters, numbers, or underscores';
            END IF;
            IF new_norm = ANY(reserved) THEN
                RAISE EXCEPTION 'This username is reserved';
            END IF;
            NEW.username := new_norm;
        END IF;
        RETURN NEW;
    END IF;

    old_norm := NULLIF(lower(trim(COALESCE(OLD.username, ''))), '');
    new_norm := NULLIF(lower(trim(COALESCE(NEW.username, ''))), '');

    IF old_norm IS DISTINCT FROM new_norm THEN
        IF old_norm IS NOT NULL
           AND COALESCE(current_setting('amniquest.allow_username_mutation', true), '') <> '1' THEN
            RAISE EXCEPTION 'Username changes must use claim_username RPC';
        END IF;
        IF new_norm IS NOT NULL THEN
            IF new_norm !~ '^[a-z0-9_]{3,24}$' THEN
                RAISE EXCEPTION 'Username must be 3 to 24 characters using letters, numbers, or underscores';
            END IF;
            IF new_norm = ANY(reserved) THEN
                RAISE EXCEPTION 'This username is reserved';
            END IF;
            NEW.username := new_norm;
        END IF;
    END IF;

    RETURN NEW;
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.protect_profile_columns() FROM PUBLIC, anon, authenticated;

DROP TRIGGER IF EXISTS trg_amniquest_protect_profile_columns ON amniquest.profiles;
CREATE TRIGGER trg_amniquest_protect_profile_columns
    BEFORE INSERT OR UPDATE ON amniquest.profiles
    FOR EACH ROW
    EXECUTE FUNCTION amniquest_private.protect_profile_columns();

-- 3. Harden username availability RPC (reject anonymous JWTs)
CREATE OR REPLACE FUNCTION amniquest.is_username_available(candidate TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    normalized TEXT := lower(trim(COALESCE(candidate, '')));
    reserved TEXT[] := ARRAY['admin', 'support', 'amni', 'amniquest', 'amnishield', 'amniblur', 'system', 'root'];
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;
    IF normalized !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN FALSE;
    END IF;
    IF normalized = ANY(reserved) THEN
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

-- 4. Harden username claim RPC (reject anonymous JWTs + enforce 30-day rename cooldown)
CREATE OR REPLACE FUNCTION amniquest.claim_username(new_username TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    normalized TEXT := lower(trim(COALESCE(new_username, '')));
    reserved TEXT[] := ARRAY['admin', 'support', 'amni', 'amniquest', 'amnishield', 'amniblur', 'system', 'root'];
    prev_norm TEXT;
    recent_rename BOOLEAN := FALSE;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    IF normalized !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Username must be 3 to 24 characters using letters, numbers, or underscores');
    END IF;

    IF normalized = ANY(reserved) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'This username is reserved');
    END IF;

    SELECT NULLIF(lower(trim(COALESCE(p.username, ''))), '')
    INTO prev_norm
    FROM amniquest.profiles p
    WHERE p.id = caller_id;

    IF prev_norm IS NOT NULL
       AND prev_norm !~ '^user_[a-z0-9]{6,8}$'
       AND prev_norm IS DISTINCT FROM normalized THEN
        SELECT EXISTS (
            SELECT 1
            FROM amniquest.username_history h
            WHERE h.user_id = caller_id
              AND h.old_username IS NOT NULL
              AND h.old_username !~ '^user_[a-z0-9]{6,8}$'
              AND h.changed_at > NOW() - INTERVAL '30 days'
        )
        INTO recent_rename;

        IF recent_rename THEN
            RETURN jsonb_build_object('ok', false, 'error', 'Username can only be changed once every 30 days');
        END IF;
    END IF;

    PERFORM set_config('amniquest.allow_username_mutation', '1', true);

    BEGIN
        INSERT INTO amniquest.profiles (id, username)
        VALUES (caller_id, normalized)
        ON CONFLICT (id) DO UPDATE
            SET username = EXCLUDED.username;
    EXCEPTION WHEN unique_violation THEN
        RETURN jsonb_build_object('ok', false, 'error', 'This username is already taken');
    END;

    RETURN jsonb_build_object('ok', true, 'username', normalized);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.claim_username(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.claim_username(TEXT) TO authenticated, service_role;

-- 5. AmniQuest-Only Data Deletion RPC (preserves auth.users & AmniShield public.* data)
CREATE OR REPLACE FUNCTION amniquest.delete_my_amniquest_data()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    DELETE FROM amniquest.quest_stats WHERE user_id = caller_id;
    DELETE FROM amniquest.quests WHERE user_id = caller_id;
    DELETE FROM amniquest.ai_feedback WHERE user_id = caller_id;
    DELETE FROM amniquest.username_history WHERE user_id = caller_id;
    DELETE FROM amniquest.profiles WHERE id = caller_id;

    RETURN jsonb_build_object('ok', true, 'global_account_preserved', true);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.delete_my_amniquest_data() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.delete_my_amniquest_data() TO authenticated, service_role;
