-- ====================================================================
-- AmniQuest Case-Insensitive Unique Username Registry & History
-- Migration: 20261210010000_amniquest_username_registry.sql
-- ====================================================================

DROP INDEX IF EXISTS amniquest.idx_amniquest_profiles_username_lower;
CREATE UNIQUE INDEX idx_amniquest_profiles_username_lower
    ON amniquest.profiles (lower(trim(username)))
    WHERE username IS NOT NULL AND trim(username) <> '';

CREATE TABLE IF NOT EXISTS amniquest.username_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    old_username TEXT,
    new_username TEXT NOT NULL,
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_amniquest_username_history_user
    ON amniquest.username_history (user_id, changed_at DESC);

ALTER TABLE amniquest.username_history ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view own username history" ON amniquest.username_history;
CREATE POLICY "Users can view own username history" ON amniquest.username_history
    FOR SELECT TO authenticated
    USING ((select auth.uid()) = user_id);

GRANT SELECT ON amniquest.username_history TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.is_username_available(candidate TEXT)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    normalized TEXT := lower(trim(COALESCE(candidate, '')));
    reserved TEXT[] := ARRAY['admin', 'support', 'amni', 'amniquest', 'amnishield', 'amniblur', 'system', 'root'];
BEGIN
    IF caller_id IS NULL THEN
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

CREATE OR REPLACE FUNCTION amniquest.claim_username(new_username TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    normalized TEXT := lower(trim(COALESCE(new_username, '')));
    reserved TEXT[] := ARRAY['admin', 'support', 'amni', 'amniquest', 'amnishield', 'amniblur', 'system', 'root'];
    prev_username TEXT;
BEGIN
    IF caller_id IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    IF normalized !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Username must be 3 to 24 characters using letters, numbers, or underscores');
    END IF;

    IF normalized = ANY(reserved) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'This username is reserved');
    END IF;

    SELECT p.username INTO prev_username
    FROM amniquest.profiles p
    WHERE p.id = caller_id;

    BEGIN
        INSERT INTO amniquest.profiles (id, username)
        VALUES (caller_id, normalized)
        ON CONFLICT (id) DO UPDATE
            SET username = EXCLUDED.username;
    EXCEPTION WHEN unique_violation THEN
        RETURN jsonb_build_object('ok', false, 'error', 'This username is already taken');
    END;

    IF prev_username IS DISTINCT FROM normalized THEN
        INSERT INTO amniquest.username_history (user_id, old_username, new_username)
        VALUES (caller_id, prev_username, normalized);
    END IF;

    RETURN jsonb_build_object('ok', true, 'username', normalized);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.claim_username(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.claim_username(TEXT) TO authenticated, service_role;
