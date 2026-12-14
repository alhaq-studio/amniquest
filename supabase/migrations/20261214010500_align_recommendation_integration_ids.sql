-- Align accountability_recommendations.integration_id constraint and RPC allowlist
-- with the exact Kotlin BaseIntegrationId values (excluding EXTERNAL_INTEGRATION).

ALTER TABLE amniquest.accountability_recommendations
    DROP CONSTRAINT IF EXISTS accountability_recommendations_integration_id_check;

ALTER TABLE amniquest.accountability_recommendations
    ADD CONSTRAINT accountability_recommendations_integration_id_check
    CHECK (
        integration_id IN (
            'DEEP_FOCUS',
            'SWIFT_MARK',
            'AI_SNAP',
            'WRITING_REFLECTION',
            'HEALTH_CONNECT',
            'AMNI_SHIELD'
        )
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
    IF p_integration_id NOT IN ('DEEP_FOCUS', 'SWIFT_MARK', 'AI_SNAP', 'WRITING_REFLECTION', 'HEALTH_CONNECT', 'AMNI_SHIELD') THEN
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
