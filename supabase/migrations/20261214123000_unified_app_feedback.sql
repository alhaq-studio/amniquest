-- Unified, Privacy-Compliant Feedback, Feature Request, and Opt-In Bug/Crash Table
-- Shared across Al-Haq Studio ecosystem apps (amniquest, amnishield, amniblur, amni_ecosystem).
-- Note: amniquest.ai_feedback stays completely separate for on-device/cloud AI quest evaluation.

CREATE TABLE IF NOT EXISTS public.app_feedback (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  app_id text NOT NULL CHECK (app_id IN ('amniquest', 'amnishield', 'amniblur', 'amni_ecosystem')),
  category text NOT NULL CHECK (category IN ('feedback', 'feature_request', 'bug_crash')),
  title text NOT NULL CHECK (char_length(trim(title)) BETWEEN 3 AND 160),
  description text NOT NULL CHECK (char_length(trim(description)) BETWEEN 10 AND 4000),
  include_logs boolean NOT NULL DEFAULT false,
  diagnostic_logs text CHECK (diagnostic_logs IS NULL OR char_length(diagnostic_logs) <= 32768),
  app_version text CHECK (app_version IS NULL OR char_length(app_version) <= 64),
  build_flavor text CHECK (build_flavor IS NULL OR char_length(build_flavor) <= 64),
  platform text NOT NULL DEFAULT 'android' CHECK (platform IN ('android', 'extension', 'desktop', 'web', 'ios')),
  device_model text CHECK (device_model IS NULL OR char_length(device_model) <= 120),
  os_info text CHECK (os_info IS NULL OR char_length(os_info) <= 160),
  user_id uuid REFERENCES auth.users(id) ON DELETE SET NULL,
  contact_email text CHECK (contact_email IS NULL OR char_length(contact_email) <= 254),
  status text NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'triaged', 'in_progress', 'resolved', 'wont_fix')),
  submitter_hash text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_app_feedback_app_created
  ON public.app_feedback (app_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_app_feedback_status_created
  ON public.app_feedback (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_app_feedback_user_id
  ON public.app_feedback (user_id)
  WHERE user_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_app_feedback_submitter_rate
  ON public.app_feedback (submitter_hash, created_at DESC)
  WHERE submitter_hash IS NOT NULL;

DROP TRIGGER IF EXISTS trg_app_feedback_updated_at ON public.app_feedback;
CREATE TRIGGER trg_app_feedback_updated_at
  BEFORE UPDATE ON public.app_feedback
  FOR EACH ROW
  EXECUTE FUNCTION public.touch_updated_at();

ALTER TABLE public.app_feedback ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.app_feedback FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.app_feedback TO authenticated;
GRANT ALL ON public.app_feedback TO service_role;

DROP POLICY IF EXISTS "Users read own submitted feedback" ON public.app_feedback;
CREATE POLICY "Users read own submitted feedback"
  ON public.app_feedback
  FOR SELECT
  TO authenticated
  USING ((select auth.uid()) = user_id);

DROP POLICY IF EXISTS "Developer admins read all app feedback" ON public.app_feedback;
CREATE POLICY "Developer admins read all app feedback"
  ON public.app_feedback
  FOR SELECT
  TO authenticated
  USING (
    EXISTS (
      SELECT 1
      FROM public.profiles p
      WHERE p.id = (select auth.uid())
        AND p.is_developer_admin = true
    )
  );
