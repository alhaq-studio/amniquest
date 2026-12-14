-- Community Hub Enhancements:
-- 1. Invited-user accept/decline for @username invites
-- 2. Allow muted groups to still store in-app nudges (phone notifications muted client-side)
-- 3. Strict zero-script Group Quest Recommendations + per-user accept/ignore state
-- 4. Owner rename_accountability_group & list_my_blocked_users RPCs

-- 1. Allow pending invitees to read group name for their pending invitation card
DROP POLICY IF EXISTS accountability_groups_select_member ON amniquest.accountability_groups;
CREATE POLICY accountability_groups_select_member
    ON amniquest.accountability_groups
    FOR SELECT TO authenticated
    USING (
        EXISTS (
            SELECT 1
            FROM amniquest.accountability_members m
            WHERE m.group_id = accountability_groups.id
              AND m.user_id = (select auth.uid())
              AND m.status IN ('active', 'pending')
        )
    );

-- Ensure invited target user can always read their own pending requests
DROP POLICY IF EXISTS accountability_requests_select_member ON amniquest.accountability_requests;
CREATE POLICY accountability_requests_select_member
    ON amniquest.accountability_requests
    FOR SELECT TO authenticated
    USING (
        target_user_id = (select auth.uid())
        OR requester_user_id = (select auth.uid())
        OR amniquest_private.is_group_owner(group_id)
        OR (status = 'info' AND amniquest_private.is_active_group_member(group_id))
    );

-- 2. Update review_accountability_request so owner-sent @username invites are accepted/declined by the invited user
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
    is_owner_invite BOOLEAN := FALSE;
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
    IF req.status <> 'pending' THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Request has already been reviewed');
    END IF;

    is_owner_invite := (
        req.request_type = 'join_request'
        AND COALESCE((req.payload->>'invited_by_owner')::boolean, FALSE) = TRUE
    );

    IF is_owner_invite THEN
        IF req.target_user_id <> caller_id THEN
            RETURN jsonb_build_object('ok', false, 'error', 'Only the invited user can accept or decline this invitation');
        END IF;
    ELSE
        IF NOT amniquest_private.is_group_owner(req.group_id) THEN
            RETURN jsonb_build_object('ok', false, 'error', 'Only the group owner can review requests');
        END IF;
    END IF;

    IF p_decision = 'approved' THEN
        IF req.request_type = 'join_request' THEN
            IF amniquest_private.is_blocked_pair(req.requester_user_id, req.target_user_id) THEN
                RETURN jsonb_build_object('ok', false, 'error', 'Cannot accept invitation from a blocked user');
            END IF;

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
            new_role := req.payload->>'new_role';
            IF new_role IN ('owner', 'member') THEN
                IF new_role = 'member' THEN
                    SELECT COUNT(*) INTO owner_count
                    FROM amniquest.accountability_members
                    WHERE group_id = req.group_id AND status = 'active' AND role = 'owner' AND user_id <> req.target_user_id;
                    IF owner_count < 1 THEN
                        RETURN jsonb_build_object('ok', false, 'error', 'Group must retain at least one owner');
                    END IF;
                END IF;
                UPDATE amniquest.accountability_members
                SET role = new_role
                WHERE group_id = req.group_id AND user_id = req.target_user_id AND status = 'active';
            END IF;

        ELSIF req.request_type = 'member_remove' THEN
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

-- 3. Update send_preset_nudge: muted groups still receive nudges inside Community Hub (phone alerts muted client-side)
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

    SELECT (m.status = 'active')
    INTO recipient_active
    FROM amniquest.accountability_members m
    WHERE m.group_id = p_group_id AND m.user_id = p_recipient_id;

    IF NOT COALESCE(recipient_active, FALSE) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Recipient is not an active group member');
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

-- 4. Safe Group Quest Recommendations (strict scalar fields, zero scripts/HTML/links)
CREATE TABLE IF NOT EXISTS amniquest.accountability_recommendations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id UUID NOT NULL REFERENCES amniquest.accountability_groups(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(trim(title)) BETWEEN 2 AND 48 AND title !~ '[<>]'),
    integration_id TEXT NOT NULL CHECK (
        integration_id IN ('DEEP_FOCUS', 'SWIFT_MARK', 'AI_SNAP', 'WRITING_REFLECTION', 'HEALTH', 'AMNISHIELD_FOCUS')
    ),
    days_of_week TEXT[] NOT NULL DEFAULT ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN'],
    start_minute_of_day INT CHECK (start_minute_of_day IS NULL OR start_minute_of_day BETWEEN 0 AND 1439),
    end_minute_of_day INT CHECK (end_minute_of_day IS NULL OR end_minute_of_day BETWEEN 1 AND 1440),
    focus_duration_minutes INT NOT NULL DEFAULT 0 CHECK (focus_duration_minutes BETWEEN 0 AND 240),
    note TEXT NOT NULL DEFAULT '' CHECK (char_length(note) <= 120 AND note !~ '[<>]'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_aq_recommendations_group_created
    ON amniquest.accountability_recommendations (group_id, created_at DESC);

CREATE TABLE IF NOT EXISTS amniquest.accountability_recommendation_states (
    recommendation_id UUID NOT NULL REFERENCES amniquest.accountability_recommendations(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    decision TEXT NOT NULL CHECK (decision IN ('added', 'ignored')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (recommendation_id, user_id)
);

ALTER TABLE amniquest.accountability_recommendations ENABLE ROW LEVEL SECURITY;
ALTER TABLE amniquest.accountability_recommendation_states ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON amniquest.accountability_recommendations FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_recommendation_states FROM anon, PUBLIC;
GRANT SELECT ON amniquest.accountability_recommendations TO authenticated;
GRANT SELECT, INSERT, UPDATE ON amniquest.accountability_recommendation_states TO authenticated;

DROP POLICY IF EXISTS accountability_recommendations_select ON amniquest.accountability_recommendations;
CREATE POLICY accountability_recommendations_select
    ON amniquest.accountability_recommendations
    FOR SELECT TO authenticated
    USING (
        amniquest_private.is_active_group_member(group_id)
        AND NOT amniquest_private.is_blocked_pair((select auth.uid()), sender_id)
    );

DROP POLICY IF EXISTS accountability_recommendation_states_self ON amniquest.accountability_recommendation_states;
CREATE POLICY accountability_recommendation_states_self
    ON amniquest.accountability_recommendation_states
    FOR ALL TO authenticated
    USING (user_id = (select auth.uid()))
    WITH CHECK (user_id = (select auth.uid()));

-- Ensure blocked users' nudges and check-ins are also filtered in RLS
DROP POLICY IF EXISTS accountability_nudges_select_self ON amniquest.accountability_nudges;
CREATE POLICY accountability_nudges_select_self
    ON amniquest.accountability_nudges
    FOR SELECT TO authenticated
    USING (
        (recipient_id = (select auth.uid()) OR sender_id = (select auth.uid()))
        AND NOT amniquest_private.is_blocked_pair((select auth.uid()), sender_id)
        AND NOT amniquest_private.is_blocked_pair((select auth.uid()), recipient_id)
    );

CREATE OR REPLACE FUNCTION amniquest.recommend_quest_to_group(
    p_group_id UUID,
    p_title TEXT,
    p_integration_id TEXT,
    p_days_of_week TEXT[],
    p_start_minute INT DEFAULT NULL,
    p_end_minute INT DEFAULT NULL,
    p_focus_minutes INT DEFAULT 0,
    p_note TEXT DEFAULT ''
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    clean_title TEXT;
    clean_note TEXT;
    clean_days TEXT[];
    rec_id UUID;
BEGIN
    IF NOT amniquest_private.is_active_group_member(p_group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'You are not an active member of this group');
    END IF;
    IF NOT amniquest_private.check_rate_limit(caller_id, 'recommend_quest_' || p_group_id::text, 86400, 5) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Daily recommendation limit reached for this group (max 5 per 24h)');
    END IF;

    -- Strip angle brackets and ASCII control characters
    clean_title := trim(regexp_replace(COALESCE(p_title, ''), '[<>\x00-\x1F\x7F]', '', 'g'));
    clean_note := trim(regexp_replace(COALESCE(p_note, ''), '[<>\x00-\x1F\x7F]', '', 'g'));
    IF char_length(clean_title) < 2 OR char_length(clean_title) > 48 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Quest title must be 2 to 48 characters');
    END IF;
    IF char_length(clean_note) > 120 THEN
        clean_note := left(clean_note, 120);
    END IF;
    IF p_integration_id NOT IN ('DEEP_FOCUS', 'SWIFT_MARK', 'AI_SNAP', 'WRITING_REFLECTION', 'HEALTH', 'AMNISHIELD_FOCUS') THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Unsupported quest type for recommendation');
    END IF;

    SELECT COALESCE(array_agg(d), ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN'])
    INTO clean_days
    FROM unnest(COALESCE(p_days_of_week, ARRAY[]::TEXT[])) AS d
    WHERE d IN ('MON','TUE','WED','THU','FRI','SAT','SUN');

    INSERT INTO amniquest.accountability_recommendations (
        group_id, sender_id, title, integration_id, days_of_week,
        start_minute_of_day, end_minute_of_day, focus_duration_minutes, note
    )
    VALUES (
        p_group_id,
        caller_id,
        clean_title,
        p_integration_id,
        clean_days,
        CASE WHEN p_start_minute BETWEEN 0 AND 1439 THEN p_start_minute ELSE NULL END,
        CASE WHEN p_end_minute BETWEEN 1 AND 1440 THEN p_end_minute ELSE NULL END,
        GREATEST(0, LEAST(COALESCE(p_focus_minutes, 0), 240)),
        clean_note
    )
    RETURNING id INTO rec_id;

    RETURN jsonb_build_object('ok', true, 'recommendation_id', rec_id);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.recommend_quest_to_group(UUID, TEXT, TEXT, TEXT[], INT, INT, INT, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.recommend_quest_to_group(UUID, TEXT, TEXT, TEXT[], INT, INT, INT, TEXT) TO authenticated, service_role;

-- 5. Owner rename group & blocked users listing RPCs
CREATE OR REPLACE FUNCTION amniquest.rename_accountability_group(
    p_group_id UUID,
    p_name TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    clean_name TEXT := trim(regexp_replace(COALESCE(p_name, ''), '[<>\x00-\x1F\x7F]', '', 'g'));
BEGIN
    IF NOT amniquest_private.is_group_owner(p_group_id) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Only the group owner can rename the group');
    END IF;
    IF char_length(clean_name) < 2 OR char_length(clean_name) > 48 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Group name must be 2 to 48 characters');
    END IF;

    UPDATE amniquest.accountability_groups
    SET name = clean_name
    WHERE id = p_group_id;

    RETURN jsonb_build_object('ok', true, 'name', clean_name);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.rename_accountability_group(UUID, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.rename_accountability_group(UUID, TEXT) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.list_my_blocked_users()
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    result JSONB;
BEGIN
    IF caller_id IS NULL THEN
        RETURN '[]'::jsonb;
    END IF;
    SELECT COALESCE(
        jsonb_agg(
            jsonb_build_object(
                'user_id', b.blocked_id,
                'username', COALESCE(NULLIF(trim(p.username), ''), 'user')
            )
            ORDER BY b.created_at DESC
        ),
        '[]'::jsonb
    )
    INTO result
    FROM amniquest.accountability_blocks b
    LEFT JOIN amniquest.profiles p ON p.id = b.blocked_id
    WHERE b.blocker_id = caller_id;

    RETURN result;
END;
$$;

REVOKE ALL ON FUNCTION amniquest.list_my_blocked_users() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.list_my_blocked_users() TO authenticated, service_role;
