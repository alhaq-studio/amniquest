-- ====================================================================
-- Auto-record all username creations and changes in username_history
-- Migration: 20261210020000_username_history_trigger.sql
-- ====================================================================

CREATE OR REPLACE FUNCTION amniquest.log_username_change()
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

DROP TRIGGER IF EXISTS trg_amniquest_profiles_username_history ON amniquest.profiles;
CREATE TRIGGER trg_amniquest_profiles_username_history
    AFTER INSERT OR UPDATE OF username ON amniquest.profiles
    FOR EACH ROW
    EXECUTE FUNCTION amniquest.log_username_change();

-- Avoid duplicate history rows when claim_username upserts into profiles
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

-- Backfill existing profiles that have a username but no history entry yet
INSERT INTO amniquest.username_history (user_id, old_username, new_username)
SELECT p.id, NULL, lower(trim(p.username))
FROM amniquest.profiles p
WHERE p.username IS NOT NULL
  AND trim(p.username) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM amniquest.username_history h WHERE h.user_id = p.id
  );
