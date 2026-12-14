-- ============================================================================
-- Account Security & Username Cooldown Status RPC
-- Returns whether the signed-in user has a password set and whether they are
-- within the 30-day username rename cooldown window.
-- ============================================================================

CREATE OR REPLACE FUNCTION amniquest.get_account_security_status()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    user_email TEXT;
    has_pwd BOOLEAN := FALSE;
    current_username TEXT;
    last_rename_at TIMESTAMPTZ;
    next_change_at TIMESTAMPTZ;
    can_change BOOLEAN := TRUE;
    days_remaining INT := 0;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object(
            'ok', false,
            'error', 'Authentication required'
        );
    END IF;

    SELECT
        u.email,
        (u.encrypted_password IS NOT NULL AND u.encrypted_password <> '')
    INTO user_email, has_pwd
    FROM auth.users u
    WHERE u.id = caller_id;

    SELECT NULLIF(lower(trim(COALESCE(p.username, ''))), '')
    INTO current_username
    FROM amniquest.profiles p
    WHERE p.id = caller_id;

    -- Placeholders (user_xxxxxx) get one free initial username claim before cooldown applies
    IF current_username IS NOT NULL AND current_username !~ '^user_[a-z0-9]{6,8}$' THEN
        SELECT MAX(h.changed_at)
        INTO last_rename_at
        FROM amniquest.username_history h
        WHERE h.user_id = caller_id
          AND h.old_username IS NOT NULL
          AND h.old_username !~ '^user_[a-z0-9]{6,8}$'
          AND h.changed_at > NOW() - INTERVAL '30 days';

        IF last_rename_at IS NOT NULL THEN
            next_change_at := last_rename_at + INTERVAL '30 days';
            can_change := FALSE;
            days_remaining := GREATEST(1, CEIL(EXTRACT(EPOCH FROM (next_change_at - NOW())) / 86400.0)::INT);
        END IF;
    END IF;

    RETURN jsonb_build_object(
        'ok', true,
        'email', COALESCE(user_email, ''),
        'has_password', COALESCE(has_pwd, false),
        'can_change_username', can_change,
        'username_next_change_at', next_change_at,
        'username_days_remaining', days_remaining
    );
END;
$$;

REVOKE ALL ON FUNCTION amniquest.get_account_security_status() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.get_account_security_status() TO authenticated, service_role;
