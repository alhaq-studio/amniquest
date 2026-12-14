-- ====================================================================
-- Official Topic Circles (Curated Public Circles, Aggregate-Only Stats)
-- ====================================================================
-- Strict invariants:
--   1. Curated exclusively by Al-Haq Studio (read-only catalog for users).
--   2. Aggregate pulse only (member_count, checkins_today). Zero usernames,
--      zero member directories, zero nudges, zero chat, zero push spam.
--   3. Opt-in quest linking deduplicated to 1 check-in per user/circle/day.
-- ====================================================================

CREATE TABLE IF NOT EXISTS amniquest.official_circles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug TEXT UNIQUE NOT NULL,
    name TEXT NOT NULL CHECK (char_length(trim(name)) BETWEEN 2 AND 48),
    description TEXT NOT NULL DEFAULT '' CHECK (char_length(description) <= 240),
    category TEXT NOT NULL DEFAULT 'Focus' CHECK (char_length(trim(category)) BETWEEN 2 AND 32),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS amniquest.official_circle_recommendations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    circle_id UUID NOT NULL REFERENCES amniquest.official_circles(id) ON DELETE CASCADE,
    title TEXT NOT NULL CHECK (char_length(trim(title)) BETWEEN 2 AND 60),
    integration_id TEXT NOT NULL CHECK (
        integration_id IN (
            'DEEP_FOCUS',
            'SWIFT_MARK',
            'AI_SNAP',
            'WRITING_REFLECTION',
            'HEALTH_CONNECT',
            'AMNI_SHIELD'
        )
    ),
    days_of_week TEXT[] NOT NULL DEFAULT ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN'],
    start_minute_of_day INT CHECK (
        start_minute_of_day IS NULL OR (start_minute_of_day >= 0 AND start_minute_of_day <= 1439)
    ),
    end_minute_of_day INT CHECK (
        end_minute_of_day IS NULL OR (end_minute_of_day >= 1 AND end_minute_of_day <= 1440)
    ),
    focus_duration_minutes INT NOT NULL DEFAULT 0 CHECK (focus_duration_minutes BETWEEN 0 AND 480),
    note TEXT NOT NULL DEFAULT '' CHECK (char_length(note) <= 140),
    sort_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS amniquest.official_circle_memberships (
    circle_id UUID NOT NULL REFERENCES amniquest.official_circles(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (circle_id, user_id)
);

CREATE TABLE IF NOT EXISTS amniquest.official_circle_daily_checkins (
    circle_id UUID NOT NULL REFERENCES amniquest.official_circles(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    checkin_date DATE NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (circle_id, user_id, checkin_date)
);

CREATE INDEX IF NOT EXISTS idx_official_circle_recs_circle_id
    ON amniquest.official_circle_recommendations (circle_id, sort_order);

CREATE INDEX IF NOT EXISTS idx_official_circle_memberships_user_id
    ON amniquest.official_circle_memberships (user_id);

CREATE INDEX IF NOT EXISTS idx_official_circle_checkins_circle_date
    ON amniquest.official_circle_daily_checkins (circle_id, checkin_date);

-- Strict RLS & Table Grants
ALTER TABLE amniquest.official_circles ENABLE ROW LEVEL SECURITY;
ALTER TABLE amniquest.official_circle_recommendations ENABLE ROW LEVEL SECURITY;
ALTER TABLE amniquest.official_circle_memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE amniquest.official_circle_daily_checkins ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON amniquest.official_circles FROM PUBLIC, anon, authenticated;
REVOKE ALL ON amniquest.official_circle_recommendations FROM PUBLIC, anon, authenticated;
REVOKE ALL ON amniquest.official_circle_memberships FROM PUBLIC, anon, authenticated;
REVOKE ALL ON amniquest.official_circle_daily_checkins FROM PUBLIC, anon, authenticated;

GRANT SELECT ON amniquest.official_circles TO authenticated;
GRANT SELECT ON amniquest.official_circle_recommendations TO authenticated;
GRANT SELECT, INSERT, DELETE ON amniquest.official_circle_memberships TO authenticated;
GRANT SELECT, INSERT ON amniquest.official_circle_daily_checkins TO authenticated;

DROP POLICY IF EXISTS official_circles_select ON amniquest.official_circles;
CREATE POLICY official_circles_select
    ON amniquest.official_circles
    FOR SELECT
    TO authenticated
    USING (
        is_active = TRUE
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

DROP POLICY IF EXISTS official_circle_recs_select ON amniquest.official_circle_recommendations;
CREATE POLICY official_circle_recs_select
    ON amniquest.official_circle_recommendations
    FOR SELECT
    TO authenticated
    USING (
        COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
        AND EXISTS (
            SELECT 1
            FROM amniquest.official_circles c
            WHERE c.id = circle_id AND c.is_active = TRUE
        )
    );

DROP POLICY IF EXISTS official_circle_memberships_select ON amniquest.official_circle_memberships;
CREATE POLICY official_circle_memberships_select
    ON amniquest.official_circle_memberships
    FOR SELECT
    TO authenticated
    USING (
        user_id = (select auth.uid())
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

DROP POLICY IF EXISTS official_circle_memberships_insert ON amniquest.official_circle_memberships;
CREATE POLICY official_circle_memberships_insert
    ON amniquest.official_circle_memberships
    FOR INSERT
    TO authenticated
    WITH CHECK (
        user_id = (select auth.uid())
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

DROP POLICY IF EXISTS official_circle_memberships_delete ON amniquest.official_circle_memberships;
CREATE POLICY official_circle_memberships_delete
    ON amniquest.official_circle_memberships
    FOR DELETE
    TO authenticated
    USING (
        user_id = (select auth.uid())
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

DROP POLICY IF EXISTS official_circle_checkins_select ON amniquest.official_circle_daily_checkins;
CREATE POLICY official_circle_checkins_select
    ON amniquest.official_circle_daily_checkins
    FOR SELECT
    TO authenticated
    USING (
        user_id = (select auth.uid())
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

DROP POLICY IF EXISTS official_circle_checkins_insert ON amniquest.official_circle_daily_checkins;
CREATE POLICY official_circle_checkins_insert
    ON amniquest.official_circle_daily_checkins
    FOR INSERT
    TO authenticated
    WITH CHECK (
        user_id = (select auth.uid())
        AND COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false) = false
    );

-- ====================================================================
-- Aggregate-Only RPCs (SECURITY DEFINER, strict caller & anon checks)
-- ====================================================================

CREATE OR REPLACE FUNCTION amniquest.list_official_circles(p_local_date DATE DEFAULT CURRENT_DATE)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    target_date DATE := COALESCE(p_local_date, CURRENT_DATE);
    result_json JSONB;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RAISE EXCEPTION 'Authentication required';
    END IF;

    SELECT COALESCE(
        jsonb_agg(
            jsonb_build_object(
                'id', c.id,
                'slug', c.slug,
                'name', c.name,
                'description', c.description,
                'category', c.category,
                'is_joined', EXISTS (
                    SELECT 1
                    FROM amniquest.official_circle_memberships m
                    WHERE m.circle_id = c.id AND m.user_id = caller_id
                ),
                'member_count', (
                    SELECT COUNT(*)::int
                    FROM amniquest.official_circle_memberships m
                    WHERE m.circle_id = c.id
                ),
                'checkins_today', (
                    SELECT COUNT(*)::int
                    FROM amniquest.official_circle_daily_checkins dc
                    WHERE dc.circle_id = c.id AND dc.checkin_date = target_date
                ),
                'checked_in_today', EXISTS (
                    SELECT 1
                    FROM amniquest.official_circle_daily_checkins dc
                    WHERE dc.circle_id = c.id
                      AND dc.user_id = caller_id
                      AND dc.checkin_date = target_date
                ),
                'recommendations', COALESCE(
                    (
                        SELECT jsonb_agg(
                            jsonb_build_object(
                                'id', r.id,
                                'title', r.title,
                                'integration_id', r.integration_id,
                                'days_of_week', to_jsonb(r.days_of_week),
                                'start_minute_of_day', r.start_minute_of_day,
                                'end_minute_of_day', r.end_minute_of_day,
                                'focus_duration_minutes', r.focus_duration_minutes,
                                'note', r.note
                            )
                            ORDER BY r.sort_order ASC, r.created_at ASC
                        )
                        FROM amniquest.official_circle_recommendations r
                        WHERE r.circle_id = c.id
                    ),
                    '[]'::jsonb
                )
            )
            ORDER BY c.sort_order ASC, c.name ASC
        ),
        '[]'::jsonb
    )
    INTO result_json
    FROM amniquest.official_circles c
    WHERE c.is_active = TRUE;

    RETURN result_json;
END;
$$;

REVOKE ALL ON FUNCTION amniquest.list_official_circles(DATE) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.list_official_circles(DATE) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.join_official_circle(p_circle_id UUID)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    joined_count INT;
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM amniquest.official_circles c
        WHERE c.id = p_circle_id AND c.is_active = TRUE
    ) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Official topic circle not found');
    END IF;

    IF EXISTS (
        SELECT 1
        FROM amniquest.official_circle_memberships m
        WHERE m.circle_id = p_circle_id AND m.user_id = caller_id
    ) THEN
        RETURN jsonb_build_object('ok', true);
    END IF;

    SELECT COUNT(*)::int
    INTO joined_count
    FROM amniquest.official_circle_memberships m
    WHERE m.user_id = caller_id;

    IF joined_count >= 5 THEN
        RETURN jsonb_build_object('ok', false, 'error', 'You can join up to 5 Official Topic Circles.');
    END IF;

    INSERT INTO amniquest.official_circle_memberships (circle_id, user_id)
    VALUES (p_circle_id, caller_id)
    ON CONFLICT (circle_id, user_id) DO NOTHING;

    RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.join_official_circle(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.join_official_circle(UUID) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.leave_official_circle(p_circle_id UUID)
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

    DELETE FROM amniquest.official_circle_memberships
    WHERE circle_id = p_circle_id AND user_id = caller_id;

    RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.leave_official_circle(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.leave_official_circle(UUID) TO authenticated, service_role;

CREATE OR REPLACE FUNCTION amniquest.record_official_circle_checkin(
    p_circle_id UUID,
    p_checkin_date DATE DEFAULT CURRENT_DATE
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    caller_id UUID := (select auth.uid());
    is_anon BOOLEAN := COALESCE(((select auth.jwt())->>'is_anonymous')::boolean, false);
    target_date DATE := COALESCE(p_checkin_date, CURRENT_DATE);
BEGIN
    IF caller_id IS NULL OR is_anon THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Authentication required');
    END IF;

    IF target_date < (CURRENT_DATE - 2) OR target_date > (CURRENT_DATE + 1) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Check-in date is outside allowed window');
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM amniquest.official_circle_memberships m
        JOIN amniquest.official_circles c ON c.id = m.circle_id
        WHERE m.circle_id = p_circle_id
          AND m.user_id = caller_id
          AND c.is_active = TRUE
    ) THEN
        RETURN jsonb_build_object('ok', false, 'error', 'Join this Official Topic Circle before recording check-ins');
    END IF;

    INSERT INTO amniquest.official_circle_daily_checkins (circle_id, user_id, checkin_date)
    VALUES (p_circle_id, caller_id, target_date)
    ON CONFLICT (circle_id, user_id, checkin_date) DO NOTHING;

    RETURN jsonb_build_object('ok', true);
END;
$$;

REVOKE ALL ON FUNCTION amniquest.record_official_circle_checkin(UUID, DATE) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION amniquest.record_official_circle_checkin(UUID, DATE) TO authenticated, service_role;

-- Update AmniQuest-Only Data Deletion RPC to also remove recommendations & official circle memberships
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
    DELETE FROM amniquest.accountability_recommendation_states WHERE user_id = caller_id;
    DELETE FROM amniquest.accountability_recommendations WHERE sender_id = caller_id;
    DELETE FROM amniquest.official_circle_daily_checkins WHERE user_id = caller_id;
    DELETE FROM amniquest.official_circle_memberships WHERE user_id = caller_id;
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

-- ====================================================================
-- Idempotent Starter Seed: Digital Detox
-- ====================================================================

INSERT INTO amniquest.official_circles (slug, name, description, category, is_active, sort_order)
VALUES (
    'digital-detox',
    'Digital Detox',
    'Build calmer daily boundaries with screen-free evenings and intentional phone-free mornings. Aggregate community pulse only - zero usernames or chat.',
    'Focus',
    TRUE,
    1
)
ON CONFLICT (slug) DO NOTHING;

INSERT INTO amniquest.official_circle_recommendations (
    circle_id,
    title,
    integration_id,
    days_of_week,
    start_minute_of_day,
    end_minute_of_day,
    focus_duration_minutes,
    note,
    sort_order
)
SELECT
    c.id,
    v.title,
    v.integration_id,
    v.days_of_week,
    v.start_minute_of_day,
    v.end_minute_of_day,
    v.focus_duration_minutes,
    v.note,
    v.sort_order
FROM amniquest.official_circles c
CROSS JOIN (
    VALUES
        (
            'Screen-Free Evening',
            'DEEP_FOCUS',
            ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN']::TEXT[],
            1260,
            1380,
            60,
            'Wind down without scrolling before sleep.',
            1
        ),
        (
            'Morning Phone-Free Hour',
            'SWIFT_MARK',
            ARRAY['MON','TUE','WED','THU','FRI','SAT','SUN']::TEXT[],
            360,
            540,
            0,
            'Start your morning before checking feeds or messages.',
            2
        )
) AS v(title, integration_id, days_of_week, start_minute_of_day, end_minute_of_day, focus_duration_minutes, note, sort_order)
WHERE c.slug = 'digital-detox'
  AND NOT EXISTS (
      SELECT 1
      FROM amniquest.official_circle_recommendations existing
      WHERE existing.circle_id = c.id
  );
