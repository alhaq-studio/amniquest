-- ====================================================================
-- Phase 2: Community Hub (Invite-Only Accountability) Schema, RLS & RPCs
-- Migration: 20261213010000_community_hub_schema_rls_rpcs.sql
--
-- Hard Guarantees:
--   - Isolated inside `amniquest` & non-exposed `amniquest_private` schemas.
--   - Zero references to `public.*` (AmniShield tables).
--   - Strict non-features: NO live chat, NO DMs, NO comments, NO file/photo sharing.
--   - Preset nudges only (`CHECK` allowlist) + rate limits + mute + block + report.
--   - Rejects anonymous JWTs (`is_anonymous = true`) across all policies & RPCs.
-- ====================================================================

-- 1. Profile Privacy-by-Default Governance Columns
ALTER TABLE amniquest.profiles
    ADD COLUMN IF NOT EXISTS allow_username_invites BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS is_supervised BOOLEAN NOT NULL DEFAULT FALSE;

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
    IF NEW.is_supervised THEN
        NEW.allow_username_invites := FALSE;
    END IF;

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

-- 2. Non-Exposed Private Helpers & Rate Limiting
GRANT USAGE ON SCHEMA amniquest_private TO authenticated, service_role;

CREATE TABLE IF NOT EXISTS amniquest_private.rate_limits (
    user_id UUID NOT NULL,
    action TEXT NOT NULL,
    window_start TIMESTAMPTZ NOT NULL,
    attempt_count INT NOT NULL DEFAULT 1,
    PRIMARY KEY (user_id, action, window_start)
);

REVOKE ALL ON TABLE amniquest_private.rate_limits FROM PUBLIC, anon, authenticated;
GRANT ALL ON TABLE amniquest_private.rate_limits TO service_role;

CREATE OR REPLACE FUNCTION amniquest_private.generate_invite_code()
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    alphabet CONSTANT TEXT := '23456789ABCDEFGHJKMNPQRSTUVWXYZ';
    bytes BYTEA := extensions.gen_random_bytes(10);
    code TEXT := '';
    i INT;
BEGIN
    FOR i IN 0..9 LOOP
        code := code || substr(alphabet, (get_byte(bytes, i) % length(alphabet)) + 1, 1);
        IF i = 4 THEN
            code := code || '-';
        END IF;
    END LOOP;
    RETURN code;
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.generate_invite_code() FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION amniquest_private.hash_invite_code(p_code TEXT)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    cleaned TEXT := upper(regexp_replace(COALESCE(p_code, ''), '[^A-Za-z0-9]', '', 'g'));
BEGIN
    IF cleaned = '' THEN
        RETURN '';
    END IF;
    RETURN encode(extensions.digest(convert_to(cleaned, 'UTF8'), 'sha256'), 'hex');
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.hash_invite_code(TEXT) FROM PUBLIC, anon, authenticated;

CREATE OR REPLACE FUNCTION amniquest_private.check_rate_limit(
    p_user_id UUID,
    p_action TEXT,
    p_window_seconds INT,
    p_max_attempts INT
)
RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    epoch_sec BIGINT := floor(extract(epoch from now()))::bigint;
    bucket_sec BIGINT := (epoch_sec / p_window_seconds) * p_window_seconds;
    w_start TIMESTAMPTZ := to_timestamp(bucket_sec);
    new_count INT;
BEGIN
    INSERT INTO amniquest_private.rate_limits (user_id, action, window_start, attempt_count)
    VALUES (p_user_id, p_action, w_start, 1)
    ON CONFLICT (user_id, action, window_start) DO UPDATE
        SET attempt_count = amniquest_private.rate_limits.attempt_count + 1
    RETURNING attempt_count INTO new_count;

    RETURN new_count <= p_max_attempts;
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.check_rate_limit(UUID, TEXT, INT, INT) FROM PUBLIC, anon, authenticated;

-- 3. Community Hub Tables (`amniquest` schema)
CREATE TABLE IF NOT EXISTS amniquest.accountability_groups (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 2 AND 48),
    invite_code_hash TEXT NOT NULL UNIQUE,
    invite_expires_at TIMESTAMPTZ NOT NULL,
    invite_revoked_at TIMESTAMPTZ,
    max_members INT NOT NULL DEFAULT 12 CHECK (max_members BETWEEN 2 AND 25),
    created_by UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS amniquest.accountability_members (
    group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    role TEXT NOT NULL CHECK (role IN ('owner', 'member')),
    status TEXT NOT NULL CHECK (status IN ('pending', 'active', 'removed')),
    display_username TEXT NOT NULL CHECK (char_length(trim(display_username)) BETWEEN 3 AND 24),
    pending_username TEXT,
    nudges_muted BOOLEAN NOT NULL DEFAULT FALSE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (group_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_aq_members_user_status
    ON amniquest.accountability_members (user_id, status);
CREATE INDEX IF NOT EXISTS idx_aq_members_group_status
    ON amniquest.accountability_members (group_id, status);

CREATE TABLE IF NOT EXISTS amniquest.accountability_checkins (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    client_event_id UUID NOT NULL UNIQUE,
    group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    quest_id TEXT NOT NULL,
    quest_label TEXT NOT NULL CHECK (char_length(trim(quest_label)) BETWEEN 1 AND 48),
    status TEXT NOT NULL CHECK (status IN ('completed', 'skipped')),
    streak INT NOT NULL DEFAULT 0 CHECK (streak >= 0),
    checkin_date DATE NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, quest_id, group_id, checkin_date)
);

CREATE INDEX IF NOT EXISTS idx_aq_checkins_group_date
    ON amniquest.accountability_checkins (group_id, checkin_date DESC);
CREATE INDEX IF NOT EXISTS idx_aq_checkins_user_date
    ON amniquest.accountability_checkins (user_id, checkin_date DESC);

CREATE TABLE IF NOT EXISTS amniquest.accountability_nudges (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    recipient_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    nudge_code TEXT NOT NULL CHECK (nudge_code IN (
        'KEEP_GOING', 'GREAT_STREAK', 'REMINDER_TODAY', 'PROUD_OF_YOU', 'LETS_FINISH_STRONG'
    )),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (sender_id <> recipient_id)
);

CREATE INDEX IF NOT EXISTS idx_aq_nudges_recipient_created
    ON amniquest.accountability_nudges (recipient_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_aq_nudges_rate
    ON amniquest.accountability_nudges (sender_id, recipient_id, group_id, created_at DESC);

CREATE TABLE IF NOT EXISTS amniquest.accountability_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE,
    requester_user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    target_user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    request_type TEXT NOT NULL CHECK (request_type IN (
        'join_request', 'username_change', 'role_change', 'member_remove', 'system_notice'
    )),
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN (
        'pending', 'approved', 'rejected', 'expired', 'info'
    )),
    reviewed_by UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_aq_requests_group_status
    ON amniquest.accountability_requests (group_id, status, created_at DESC);

CREATE TABLE IF NOT EXISTS amniquest.accountability_blocks (
    blocker_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX IF NOT EXISTS idx_aq_blocks_blocked
    ON amniquest.accountability_blocks (blocked_id);

CREATE TABLE IF NOT EXISTS amniquest.accountability_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    group_id UUID REFERENCES amniquest.accountability_groups(id) ON DELETE SET NULL,
    reported_user_id UUID REFERENCES auth.users(id) ON DELETE SET NULL,
    target_type TEXT NOT NULL CHECK (target_type IN (
        'group_name', 'username', 'quest_label', 'member'
    )),
    target_id TEXT NOT NULL CHECK (char_length(trim(target_id)) BETWEEN 1 AND 128),
    reason_code TEXT NOT NULL CHECK (reason_code IN (
        'harassment', 'inappropriate_name', 'impersonation', 'child_safety', 'spam', 'other'
    )),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_aq_reports_reporter
    ON amniquest.accountability_reports (reporter_id, created_at DESC);

-- 4. Private RLS Helper Functions (non-recursive)
CREATE OR REPLACE FUNCTION amniquest_private.is_active_group_member(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT (select auth.uid()) IS NOT NULL
       AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
       AND EXISTS (
           SELECT 1
           FROM amniquest.accountability_members m
           WHERE m.group_id = p_group_id
             AND m.user_id = (select auth.uid())
             AND m.status = 'active'
       );
$$;

REVOKE ALL ON FUNCTION amniquest_private.is_active_group_member(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest_private.is_active_group_member(UUID) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest_private.is_group_owner(p_group_id UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT (select auth.uid()) IS NOT NULL
       AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
       AND EXISTS (
           SELECT 1
           FROM amniquest.accountability_members m
           WHERE m.group_id = p_group_id
             AND m.user_id = (select auth.uid())
             AND m.status = 'active'
             AND m.role = 'owner'
       );
$$;

REVOKE ALL ON FUNCTION amniquest_private.is_group_owner(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest_private.is_group_owner(UUID) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest_private.is_blocked_pair(p_user_a UUID, p_user_b UUID)
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM amniquest.accountability_blocks b
        WHERE (b.blocker_id = p_user_a AND b.blocked_id = p_user_b)
           OR (b.blocker_id = p_user_b AND b.blocked_id = p_user_a)
    );
$$;

REVOKE ALL ON FUNCTION amniquest_private.is_blocked_pair(UUID, UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest_private.is_blocked_pair(UUID, UUID) TO authenticated, service_role;

-- 5. Least-Privilege Column Grants & RLS Policies
REVOKE ALL ON amniquest.accountability_groups FROM PUBLIC, anon, authenticated;
GRANT SELECT (id, name, invite_expires_at, invite_revoked_at, max_members, created_by, created_at)
    ON amniquest.accountability_groups TO authenticated;
GRANT ALL ON amniquest.accountability_groups TO service_role;

ALTER TABLE amniquest.accountability_groups ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Active members view accountability groups" ON amniquest.accountability_groups;
CREATE POLICY "Active members view accountability groups" ON amniquest.accountability_groups
    FOR SELECT TO authenticated
    USING ((select amniquest_private.is_active_group_member(id)));

REVOKE ALL ON amniquest.accountability_members FROM PUBLIC, anon, authenticated;
GRANT SELECT ON amniquest.accountability_members TO authenticated;
GRANT UPDATE (nudges_muted) ON amniquest.accountability_members TO authenticated;
GRANT ALL ON amniquest.accountability_members TO service_role;

ALTER TABLE amniquest.accountability_members ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Members view group roster or own membership" ON amniquest.accountability_members;
CREATE POLICY "Members view group roster or own membership" ON amniquest.accountability_members
    FOR SELECT TO authenticated
    USING (
        (
            (select auth.uid()) IS NOT NULL
            AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
            AND (select auth.uid()) = user_id
        )
        OR (select amniquest_private.is_active_group_member(group_id))
    );

DROP POLICY IF EXISTS "Members update own mute setting" ON amniquest.accountability_members;
CREATE POLICY "Members update own mute setting" ON amniquest.accountability_members
    FOR UPDATE TO authenticated
    USING (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = user_id
        AND status = 'active'
    )
    WITH CHECK (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = user_id
    );

REVOKE ALL ON amniquest.accountability_checkins FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON amniquest.accountability_checkins TO authenticated;
GRANT ALL ON amniquest.accountability_checkins TO service_role;

ALTER TABLE amniquest.accountability_checkins ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Members view unblocked group checkins" ON amniquest.accountability_checkins;
CREATE POLICY "Members view unblocked group checkins" ON amniquest.accountability_checkins
    FOR SELECT TO authenticated
    USING (
        (select amniquest_private.is_active_group_member(group_id))
        AND NOT (select amniquest_private.is_blocked_pair((select auth.uid()), user_id))
    );

DROP POLICY IF EXISTS "Members insert own checkins" ON amniquest.accountability_checkins;
CREATE POLICY "Members insert own checkins" ON amniquest.accountability_checkins
    FOR INSERT TO authenticated
    WITH CHECK (
        (select auth.uid()) = user_id
        AND (select amniquest_private.is_active_group_member(group_id))
    );

DROP POLICY IF EXISTS "Members update own checkins" ON amniquest.accountability_checkins;
CREATE POLICY "Members update own checkins" ON amniquest.accountability_checkins
    FOR UPDATE TO authenticated
    USING (
        (select auth.uid()) = user_id
        AND (select amniquest_private.is_active_group_member(group_id))
    )
    WITH CHECK (
        (select auth.uid()) = user_id
        AND (select amniquest_private.is_active_group_member(group_id))
    );

DROP POLICY IF EXISTS "Members delete own checkins" ON amniquest.accountability_checkins;
CREATE POLICY "Members delete own checkins" ON amniquest.accountability_checkins
    FOR DELETE TO authenticated
    USING (
        (select auth.uid()) = user_id
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

REVOKE ALL ON amniquest.accountability_nudges FROM PUBLIC, anon, authenticated;
GRANT SELECT ON amniquest.accountability_nudges TO authenticated;
GRANT ALL ON amniquest.accountability_nudges TO service_role;

ALTER TABLE amniquest.accountability_nudges ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view unblocked nudges involving them" ON amniquest.accountability_nudges;
CREATE POLICY "Users view unblocked nudges involving them" ON amniquest.accountability_nudges
    FOR SELECT TO authenticated
    USING (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND ((select auth.uid()) = recipient_id OR (select auth.uid()) = sender_id)
        AND NOT (select amniquest_private.is_blocked_pair(sender_id, recipient_id))
    );

REVOKE ALL ON amniquest.accountability_requests FROM PUBLIC, anon, authenticated;
GRANT SELECT ON amniquest.accountability_requests TO authenticated;
GRANT ALL ON amniquest.accountability_requests TO service_role;

ALTER TABLE amniquest.accountability_requests ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Members view relevant accountability requests" ON amniquest.accountability_requests;
CREATE POLICY "Members view relevant accountability requests" ON amniquest.accountability_requests
    FOR SELECT TO authenticated
    USING (
        (select amniquest_private.is_group_owner(group_id))
        OR (
            (select amniquest_private.is_active_group_member(group_id))
            AND (
                request_type = 'system_notice'
                OR (select auth.uid()) = requester_user_id
                OR (select auth.uid()) = target_user_id
            )
        )
        OR (
            (select auth.uid()) IS NOT NULL
            AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
            AND (select auth.uid()) = requester_user_id
        )
    );

REVOKE ALL ON amniquest.accountability_blocks FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, DELETE ON amniquest.accountability_blocks TO authenticated;
GRANT ALL ON amniquest.accountability_blocks TO service_role;

ALTER TABLE amniquest.accountability_blocks ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view own blocks" ON amniquest.accountability_blocks;
CREATE POLICY "Users view own blocks" ON amniquest.accountability_blocks
    FOR SELECT TO authenticated
    USING (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = blocker_id
    );

DROP POLICY IF EXISTS "Users insert own blocks" ON amniquest.accountability_blocks;
CREATE POLICY "Users insert own blocks" ON amniquest.accountability_blocks
    FOR INSERT TO authenticated
    WITH CHECK (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = blocker_id
    );

DROP POLICY IF EXISTS "Users delete own blocks" ON amniquest.accountability_blocks;
CREATE POLICY "Users delete own blocks" ON amniquest.accountability_blocks
    FOR DELETE TO authenticated
    USING (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = blocker_id
    );

REVOKE ALL ON amniquest.accountability_reports FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT ON amniquest.accountability_reports TO authenticated;
GRANT ALL ON amniquest.accountability_reports TO service_role;

ALTER TABLE amniquest.accountability_reports ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users view own reports" ON amniquest.accountability_reports;
CREATE POLICY "Users view own reports" ON amniquest.accountability_reports
    FOR SELECT TO authenticated
    USING (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = reporter_id
    );

DROP POLICY IF EXISTS "Users insert own reports" ON amniquest.accountability_reports;
CREATE POLICY "Users insert own reports" ON amniquest.accountability_reports
    FOR INSERT TO authenticated
    WITH CHECK (
        (select auth.uid()) IS NOT NULL
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND (select auth.uid()) = reporter_id
    );

-- 6. Audited Community Hub RPCs
CREATE OR REPLACE FUNCTION amniquest.create_accountability_group(
    p_name TEXT,
    p_max_members INT DEFAULT 12
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    clean_name TEXT := trim(COALESCE(p_name, ''));
    caller_username TEXT;
    caller_supervised BOOLEAN := FALSE;
    raw_code TEXT;
    code_hash TEXT;
    new_group_id UUID;
    owned_count INT;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;
    IF char_length(clean_name) < 2 OR char_length(clean_name) > 48 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Group name must be 2 to 48 characters');
    END IF;
    IF p_max_members < 2 OR p_max_members > 25 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Group size must be between 2 and 25');
    END IF;

    SELECT lower(trim(p.username)), p.is_supervised
    INTO caller_username, caller_supervised
    FROM amniquest.profiles p
    WHERE p.id = caller_id;

    IF caller_username IS NULL OR caller_username !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Please set a valid username before creating a group');
    END IF;
    IF caller_supervised THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Supervised accounts cannot create accountability groups');
    END IF;

    SELECT COUNT(*) INTO owned_count
    FROM amniquest.accountability_members m
    WHERE m.user_id = caller_id AND m.status = 'active' AND m.role = 'owner';

    IF owned_count >= 10 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Maximum number of owned groups reached');
    END IF;

    IF NOT amniquest_private.check_rate_limit(caller_id, 'create_group', 3600, 10) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Too many groups created recently. Please try again later.');
    END IF;

    raw_code := amniquest_private.generate_invite_code();
    code_hash := amniquest_private.hash_invite_code(raw_code);

    INSERT INTO amniquest.accountability_groups (
        name, invite_code_hash, invite_expires_at, max_members, created_by
    )
    VALUES (
        clean_name, code_hash, NOW() + INTERVAL '7 days', p_max_members, caller_id
    )
    RETURNING id INTO new_group_id;

    INSERT INTO amniquest.accountability_members (
        group_id, user_id, role, status, display_username
    )
    VALUES (
        new_group_id, caller_id, 'owner', 'active', caller_username
    );

    RETURN jsonb_build_object(
        'ok', true,
        'group_id', new_group_id,
        'name', clean_name,
        'invite_code', raw_code
    );
END;
$$;

REVOKE ALL ON FUNCTION amniquest.create_accountability_group(TEXT, INT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.create_accountability_group(TEXT, INT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.rotate_group_invite_code(p_group_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    raw_code TEXT;
    code_hash TEXT;
BEGIN
    IF NOT amniquest_private.is_group_owner(p_group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Only group owners can manage invite codes');
    END IF;
    IF NOT amniquest_private.check_rate_limit(caller_id, 'rotate_invite', 3600, 20) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Rate limit reached. Please try again later.');
    END IF;

    raw_code := amniquest_private.generate_invite_code();
    code_hash := amniquest_private.hash_invite_code(raw_code);

    UPDATE amniquest.accountability_groups
    SET invite_code_hash = code_hash,
        invite_expires_at = NOW() + INTERVAL '7 days',
        invite_revoked_at = NULL
    WHERE id = p_group_id;

    RETURN jsonb_build_object('ok', true, 'invite_code', raw_code);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.rotate_group_invite_code(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.rotate_group_invite_code(UUID) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.request_join_by_invite_code(p_invite_code TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    code_hash TEXT := amniquest_private.hash_invite_code(p_invite_code);
    caller_username TEXT;
    grp RECORD;
    active_count INT;
    existing_member RECORD;
    req_id UUID;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;
    IF code_hash = '' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Invalid or expired invite code');
    END IF;
    IF NOT amniquest_private.check_rate_limit(caller_id, 'redeem_invite', 3600, 10) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Too many attempts. Please wait before trying again.');
    END IF;

    SELECT lower(trim(p.username)) INTO caller_username
    FROM amniquest.profiles p
    WHERE p.id = caller_id;

    IF caller_username IS NULL OR caller_username !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Please set a valid username before joining a group');
    END IF;

    SELECT id, max_members, invite_expires_at, invite_revoked_at
    INTO grp
    FROM amniquest.accountability_groups
    WHERE invite_code_hash = code_hash;

    IF grp.id IS NULL OR grp.invite_revoked_at IS NOT NULL OR grp.invite_expires_at <= NOW() THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Invalid or expired invite code');
    END IF;

    SELECT * INTO existing_member
    FROM amniquest.accountability_members
    WHERE group_id = grp.id AND user_id = caller_id;

    IF existing_member.user_id IS NOT NULL THEN
        IF existing_member.status = 'active' THEN
            RETURN jsonb_build_object('ok', false, 'error', 'You are already a member of this group');
        ELSIF existing_member.status = 'pending' THEN
            RETURN jsonb_build_object('ok', true, 'status', 'pending');
        END IF;
    END IF;

    SELECT COUNT(*) INTO active_count
    FROM amniquest.accountability_members
    WHERE group_id = grp.id AND status = 'active';

    IF active_count >= grp.max_members THEN
        RETURN jsonb_build_object('ok', false, 'error', 'This group has reached its member limit');
    END IF;

    INSERT INTO amniquest.accountability_members (
        group_id, user_id, role, status, display_username
    )
    VALUES (
        grp.id, caller_id, 'member', 'pending', caller_username
    )
    ON CONFLICT (group_id, user_id) DO UPDATE
        SET status = 'pending',
            role = 'member',
            display_username = EXCLUDED.display_username,
            pending_username = NULL;

    INSERT INTO amniquest.accountability_requests (
        group_id, requester_user_id, target_user_id, request_type, payload, status
    )
    VALUES (
        grp.id,
        caller_id,
        caller_id,
        'join_request',
        jsonb_build_object('username', caller_username),
        'pending'
    )
    RETURNING id INTO req_id;

    RETURN jsonb_build_object('ok', true, 'status', 'pending', 'request_id', req_id);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.request_join_by_invite_code(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.request_join_by_invite_code(TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.lookup_invitable_username(p_username TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    normalized TEXT := lower(trim(COALESCE(p_username, '')));
    target_row RECORD;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;
    IF NOT amniquest_private.check_rate_limit(caller_id, 'lookup_username', 3600, 15) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Too many lookups. Please try again later.');
    END IF;
    IF normalized !~ '^[a-z0-9_]{3,24}$' THEN
        RETURN jsonb_build_object('ok', true, 'invitable', false);
    END IF;

    SELECT p.id, p.allow_username_invites, p.is_supervised
    INTO target_row
    FROM amniquest.profiles p
    WHERE lower(trim(p.username)) = normalized;

    IF target_row.id IS NULL
       OR target_row.id = caller_id
       OR target_row.is_supervised
       OR NOT target_row.allow_username_invites
       OR amniquest_private.is_blocked_pair(caller_id, target_row.id) THEN
        RETURN jsonb_build_object('ok', true, 'invitable', false);
    END IF;

    RETURN jsonb_build_object('ok', true, 'invitable', true, 'username', normalized);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.lookup_invitable_username(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.lookup_invitable_username(TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.invite_by_username(p_group_id UUID, p_username TEXT)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    normalized TEXT := lower(trim(COALESCE(p_username, '')));
    target_row RECORD;
    active_count INT;
    grp_max INT;
BEGIN
    IF NOT amniquest_private.is_group_owner(p_group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Only group owners can invite by username');
    END IF;
    IF NOT amniquest_private.check_rate_limit(caller_id, 'invite_username', 3600, 15) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Rate limit reached. Please try again later.');
    END IF;

    SELECT p.id, p.allow_username_invites, p.is_supervised
    INTO target_row
    FROM amniquest.profiles p
    WHERE lower(trim(p.username)) = normalized;

    IF target_row.id IS NULL
       OR target_row.id = caller_id
       OR target_row.is_supervised
       OR NOT target_row.allow_username_invites
       OR amniquest_private.is_blocked_pair(caller_id, target_row.id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'User is not available for username invites');
    END IF;

    SELECT max_members INTO grp_max FROM amniquest.accountability_groups WHERE id = p_group_id;
    SELECT COUNT(*) INTO active_count FROM amniquest.accountability_members WHERE group_id = p_group_id AND status = 'active';
    IF active_count >= grp_max THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Group has reached its member limit');
    END IF;

    INSERT INTO amniquest.accountability_members (
        group_id, user_id, role, status, display_username
    )
    VALUES (
        p_group_id, target_row.id, 'member', 'pending', normalized
    )
    ON CONFLICT (group_id, user_id) DO NOTHING;

    INSERT INTO amniquest.accountability_requests (
        group_id, requester_user_id, target_user_id, request_type, payload, status
    )
    VALUES (
        p_group_id,
        caller_id,
        target_row.id,
        'join_request',
        jsonb_build_object('username', normalized, 'invited_by_owner', true),
        'pending'
    );

    RETURN jsonb_build_object('ok', true, 'username', normalized);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.invite_by_username(UUID, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.invite_by_username(UUID, TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.review_accountability_request(
    p_request_id UUID,
    p_decision TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    req RECORD;
    grp_max INT;
    active_count INT;
    owner_count INT;
    target_member RECORD;
    latest_username TEXT;
    new_role TEXT;
BEGIN
    IF p_decision NOT IN ('approved', 'rejected') THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Invalid decision');
    END IF;

    SELECT * INTO req
    FROM amniquest.accountability_requests
    WHERE id = p_request_id
    FOR UPDATE;

    IF req.id IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Request not found');
    END IF;
    IF NOT amniquest_private.is_group_owner(req.group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Only the group owner can review requests');
    END IF;
    IF req.status <> 'pending' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Request has already been reviewed');
    END IF;

    IF p_decision = 'approved' THEN
        IF req.request_type = 'join_request' THEN
            SELECT max_members INTO grp_max FROM amniquest.accountability_groups WHERE id = req.group_id;
            SELECT COUNT(*) INTO active_count FROM amniquest.accountability_members WHERE group_id = req.group_id AND status = 'active';
            IF active_count >= grp_max THEN
                RETURN jsonb_build_object('ok', false, 'error', 'Group has reached its member limit');
            END IF;

            SELECT lower(trim(p.username)) INTO latest_username FROM amniquest.profiles p WHERE p.id = req.target_user_id;

            UPDATE amniquest.accountability_members
            SET status = 'active',
                joined_at = NOW(),
                display_username = COALESCE(NULLIF(latest_username, ''), display_username),
                pending_username = NULL
            WHERE group_id = req.group_id AND user_id = req.target_user_id;

            INSERT INTO amniquest.accountability_requests (
                group_id, requester_user_id, target_user_id, request_type, payload, status, reviewed_by, reviewed_at
            ) VALUES (
                req.group_id,
                caller_id,
                req.target_user_id,
                'system_notice',
                jsonb_build_object('notice', 'member_joined', 'username', COALESCE(NULLIF(latest_username, ''), req.payload->>'username')),
                'info',
                caller_id,
                NOW()
            );

        ELSIF req.request_type = 'username_change' THEN
            SELECT * INTO target_member
            FROM amniquest.accountability_members
            WHERE group_id = req.group_id AND user_id = req.target_user_id AND status = 'active'
            FOR UPDATE;

            IF target_member.user_id IS NOT NULL THEN
                latest_username := COALESCE(NULLIF(target_member.pending_username, ''), req.payload->>'new_username');
                IF latest_username IS NOT NULL AND latest_username <> '' THEN
                    UPDATE amniquest.accountability_members
                    SET display_username = latest_username,
                        pending_username = NULL
                    WHERE group_id = req.group_id AND user_id = req.target_user_id;

                    INSERT INTO amniquest.accountability_requests (
                        group_id, requester_user_id, target_user_id, request_type, payload, status, reviewed_by, reviewed_at
                    ) VALUES (
                        req.group_id,
                        caller_id,
                        req.target_user_id,
                        'system_notice',
                        jsonb_build_object(
                            'notice', 'username_updated',
                            'old_username', target_member.display_username,
                            'new_username', latest_username
                        ),
                        'info',
                        caller_id,
                        NOW()
                    );
                END IF;
            END IF;

        ELSIF req.request_type = 'role_change' THEN
            new_role := req.payload->>'role';
            IF new_role NOT IN ('owner', 'member') THEN
                RETURN jsonb_build_object('ok', false, 'error', 'Invalid role');
            END IF;
            IF new_role = 'member' THEN
                SELECT COUNT(*) INTO owner_count
                FROM amniquest.accountability_members
                WHERE group_id = req.group_id AND status = 'active' AND role = 'owner' AND user_id <> req.target_user_id;
                IF owner_count = 0 THEN
                    RETURN jsonb_build_object('ok', false, 'error', 'Group must retain at least one owner');
                END IF;
            END IF;

            UPDATE amniquest.accountability_members
            SET role = new_role
            WHERE group_id = req.group_id AND user_id = req.target_user_id AND status = 'active';

        ELSIF req.request_type = 'member_remove' THEN
            SELECT COUNT(*) INTO owner_count
            FROM amniquest.accountability_members
            WHERE group_id = req.group_id AND status = 'active' AND role = 'owner' AND user_id <> req.target_user_id;
            IF req.target_user_id = caller_id AND owner_count = 0 THEN
                RETURN jsonb_build_object('ok', false, 'error', 'Transfer ownership before removing yourself');
            END IF;

            UPDATE amniquest.accountability_members
            SET status = 'removed'
            WHERE group_id = req.group_id AND user_id = req.target_user_id;
        END IF;
    ELSE
        IF req.request_type = 'join_request' THEN
            UPDATE amniquest.accountability_members
            SET status = 'removed'
            WHERE group_id = req.group_id AND user_id = req.target_user_id AND status = 'pending';
        ELSIF req.request_type = 'username_change' THEN
            UPDATE amniquest.accountability_members
            SET pending_username = NULL
            WHERE group_id = req.group_id AND user_id = req.target_user_id;
        END IF;
    END IF;

    UPDATE amniquest.accountability_requests
    SET status = p_decision,
        reviewed_by = caller_id,
        reviewed_at = NOW()
    WHERE id = p_request_id;

    RETURN jsonb_build_object('ok', true, 'status', p_decision);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.review_accountability_request(UUID, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.review_accountability_request(UUID, TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.send_preset_nudge(
    p_group_id UUID,
    p_recipient_id UUID,
    p_nudge_code TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    recipient_muted BOOLEAN := FALSE;
    recipient_active BOOLEAN := FALSE;
    recent_count INT := 0;
BEGIN
    IF NOT amniquest_private.is_active_group_member(p_group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'You are not an active member of this group');
    END IF;
    IF p_recipient_id IS NULL OR p_recipient_id = caller_id THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Invalid nudge recipient');
    END IF;
    IF p_nudge_code NOT IN ('KEEP_GOING', 'GREAT_STREAK', 'REMINDER_TODAY', 'PROUD_OF_YOU', 'LETS_FINISH_STRONG') THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Invalid preset nudge code');
    END IF;
    IF amniquest_private.is_blocked_pair(caller_id, p_recipient_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Cannot nudge this user');
    END IF;

    SELECT (m.status = 'active'), m.nudges_muted
    INTO recipient_active, recipient_muted
    FROM amniquest.accountability_members m
    WHERE m.group_id = p_group_id AND m.user_id = p_recipient_id;

    IF NOT COALESCE(recipient_active, FALSE) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Recipient is not an active group member');
    END IF;
    IF COALESCE(recipient_muted, FALSE) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Recipient has muted nudges in this group');
    END IF;

    SELECT COUNT(*) INTO recent_count
    FROM amniquest.accountability_nudges n
    WHERE n.group_id = p_group_id
      AND n.sender_id = caller_id
      AND n.recipient_id = p_recipient_id
      AND n.created_at > NOW() - INTERVAL '24 hours';

    IF recent_count >= 3 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Daily nudge limit reached for this partner (max 3 per 24h)');
    END IF;

    INSERT INTO amniquest.accountability_nudges (group_id, sender_id, recipient_id, nudge_code)
    VALUES (p_group_id, caller_id, p_recipient_id, p_nudge_code);

    RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.send_preset_nudge(UUID, UUID, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.send_preset_nudge(UUID, UUID, TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.leave_accountability_group(
    p_group_id UUID,
    p_new_owner_id UUID DEFAULT NULL
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    caller_role TEXT;
    other_owners INT;
    successor_id UUID;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    SELECT m.role INTO caller_role
    FROM amniquest.accountability_members m
    WHERE m.group_id = p_group_id AND m.user_id = caller_id AND m.status = 'active'
    FOR UPDATE;

    IF caller_role IS NULL THEN
        RETURN jsonb_build_object('ok', false, 'error', 'You are not an active member of this group');
    END IF;

    IF caller_role = 'owner' THEN
        SELECT COUNT(*) INTO other_owners
        FROM amniquest.accountability_members
        WHERE group_id = p_group_id AND user_id <> caller_id AND status = 'active' AND role = 'owner';

        IF other_owners = 0 THEN
            IF p_new_owner_id IS NOT NULL THEN
                SELECT user_id INTO successor_id
                FROM amniquest.accountability_members
                WHERE group_id = p_group_id AND user_id = p_new_owner_id AND status = 'active' AND user_id <> caller_id;
            ELSE
                SELECT user_id INTO successor_id
                FROM amniquest.accountability_members
                WHERE group_id = p_group_id AND user_id <> caller_id AND status = 'active'
                ORDER BY joined_at ASC
                LIMIT 1;
            END IF;

            IF successor_id IS NOT NULL THEN
                UPDATE amniquest.accountability_members
                SET role = 'owner'
                WHERE group_id = p_group_id AND user_id = successor_id;
            ELSE
                DELETE FROM amniquest.accountability_groups WHERE id = p_group_id;
                RETURN jsonb_build_object('ok', true, 'group_deleted', true);
            END IF;
        END IF;
    END IF;

    DELETE FROM amniquest.accountability_checkins WHERE group_id = p_group_id AND user_id = caller_id;
    UPDATE amniquest.accountability_members
    SET status = 'removed', role = 'member'
    WHERE group_id = p_group_id AND user_id = caller_id;

    RETURN jsonb_build_object('ok', true, 'group_deleted', false);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.leave_accountability_group(UUID, UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.leave_accountability_group(UUID, UUID) TO authenticated, service_role;

-- 7. Update claim_username & delete_my_amniquest_data to integrate cleanly with Community Hub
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
    mem RECORD;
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

    IF prev_norm IS DISTINCT FROM normalized THEN
        FOR mem IN
            SELECT m.group_id, m.role, m.display_username
            FROM amniquest.accountability_members m
            WHERE m.user_id = caller_id AND m.status = 'active'
        LOOP
            IF mem.role = 'owner' THEN
                UPDATE amniquest.accountability_members
                SET display_username = normalized,
                    pending_username = NULL
                WHERE group_id = mem.group_id AND user_id = caller_id;

                INSERT INTO amniquest.accountability_requests (
                    group_id, requester_user_id, target_user_id, request_type, payload, status, reviewed_by, reviewed_at
                ) VALUES (
                    mem.group_id,
                    caller_id,
                    caller_id,
                    'system_notice',
                    jsonb_build_object('notice', 'username_updated', 'old_username', mem.display_username, 'new_username', normalized),
                    'info',
                    caller_id,
                    NOW()
                );
            ELSE
                UPDATE amniquest.accountability_members
                SET pending_username = normalized
                WHERE group_id = mem.group_id AND user_id = caller_id;

                UPDATE amniquest.accountability_requests
                SET status = 'expired'
                WHERE group_id = mem.group_id
                  AND target_user_id = caller_id
                  AND request_type = 'username_change'
                  AND status = 'pending';

                INSERT INTO amniquest.accountability_requests (
                    group_id, requester_user_id, target_user_id, request_type, payload, status
                ) VALUES (
                    mem.group_id,
                    caller_id,
                    caller_id,
                    'username_change',
                    jsonb_build_object('old_username', mem.display_username, 'new_username', normalized),
                    'pending'
                );
            END IF;
        END LOOP;
    END IF;

    RETURN jsonb_build_object('ok', true, 'username', normalized);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.claim_username(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.claim_username(TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.delete_my_amniquest_data()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    grp RECORD;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    FOR grp IN
        SELECT m.group_id
        FROM amniquest.accountability_members m
        WHERE m.user_id = caller_id AND m.status = 'active'
    LOOP
        PERFORM amniquest.leave_accountability_group(grp.group_id, NULL);
    END LOOP;

    DELETE FROM amniquest.accountability_blocks WHERE blocker_id = caller_id OR blocked_id = caller_id;
    DELETE FROM amniquest.accountability_nudges WHERE sender_id = caller_id OR recipient_id = caller_id;
    DELETE FROM amniquest.accountability_checkins WHERE user_id = caller_id;
    DELETE FROM amniquest.accountability_requests WHERE requester_user_id = caller_id OR target_user_id = caller_id;
    DELETE FROM amniquest.accountability_members WHERE user_id = caller_id;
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

-- 8. Retention Purge Helper (90d checkins, 60d nudges, 30d expired requests, 365d reports)
CREATE OR REPLACE FUNCTION amniquest_private.purge_expired_community_data()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    deleted_checkins INT := 0;
    deleted_nudges INT := 0;
    deleted_requests INT := 0;
    deleted_reports INT := 0;
BEGIN
    DELETE FROM amniquest.accountability_checkins WHERE completed_at < NOW() - INTERVAL '90 days';
    GET DIAGNOSTICS deleted_checkins = ROW_COUNT;

    DELETE FROM amniquest.accountability_nudges WHERE created_at < NOW() - INTERVAL '60 days';
    GET DIAGNOSTICS deleted_nudges = ROW_COUNT;

    DELETE FROM amniquest.accountability_requests
    WHERE created_at < NOW() - INTERVAL '30 days' AND status <> 'pending';
    GET DIAGNOSTICS deleted_requests = ROW_COUNT;

    DELETE FROM amniquest.accountability_reports WHERE created_at < NOW() - INTERVAL '365 days';
    GET DIAGNOSTICS deleted_reports = ROW_COUNT;

    DELETE FROM amniquest_private.rate_limits WHERE window_start < NOW() - INTERVAL '24 hours';

    RETURN jsonb_build_object(
        'deleted_checkins', deleted_checkins,
        'deleted_nudges', deleted_nudges,
        'deleted_requests', deleted_requests,
        'deleted_reports', deleted_reports
    );
END;
$$;

REVOKE ALL ON FUNCTION amniquest_private.purge_expired_community_data() FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION amniquest_private.purge_expired_community_data() TO service_role;
