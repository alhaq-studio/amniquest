-- Phase 1: Multi-App Billing Catalog & Server-Owned User Entitlements
-- Shared central auth & billing tables in public; AmniQuest helper in amniquest_private.
-- Recurring cloud subscriptions only (no ads, no lifetime cloud tier).

CREATE TABLE IF NOT EXISTS public.billing_products (
  product_key text PRIMARY KEY CHECK (product_key ~ '^[a-z0-9_]+$'),
  display_name text NOT NULL,
  app_id text NOT NULL CHECK (app_id IN ('amnishield', 'amniquest', 'ecosystem')),
  stripe_product_id_sandbox text UNIQUE,
  stripe_product_id_live text UNIQUE,
  stripe_monthly_price_id_sandbox text UNIQUE,
  stripe_yearly_price_id_sandbox text UNIQUE,
  stripe_monthly_price_id_live text UNIQUE,
  stripe_yearly_price_id_live text UNIQUE,
  play_monthly_product_id text UNIQUE,
  play_yearly_product_id text UNIQUE,
  deep_link_scheme text NOT NULL CHECK (deep_link_scheme ~ '^[a-z][a-z0-9+.-]*$'),
  features text[] NOT NULL DEFAULT '{}',
  is_recurring_only boolean NOT NULL DEFAULT true,
  is_active boolean NOT NULL DEFAULT true,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now()
);

DROP TRIGGER IF EXISTS trg_billing_products_updated_at ON public.billing_products;
CREATE TRIGGER trg_billing_products_updated_at
  BEFORE UPDATE ON public.billing_products
  FOR EACH ROW
  EXECUTE FUNCTION public.touch_updated_at();

ALTER TABLE public.billing_products ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.billing_products FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.billing_products TO authenticated;
GRANT ALL ON public.billing_products TO service_role;

DROP POLICY IF EXISTS "Authenticated users read active billing products" ON public.billing_products;
CREATE POLICY "Authenticated users read active billing products"
  ON public.billing_products
  FOR SELECT
  TO authenticated
  USING (is_active = true);

INSERT INTO public.billing_products (
  product_key,
  display_name,
  app_id,
  stripe_product_id_sandbox,
  stripe_monthly_price_id_sandbox,
  stripe_yearly_price_id_sandbox,
  play_monthly_product_id,
  play_yearly_product_id,
  deep_link_scheme,
  features,
  is_recurring_only,
  is_active
) VALUES
  (
    'amnishield_pro',
    'AmniShield Pro',
    'amnishield',
    'prod_V1dPxNI7fwrIkn',
    'price_1U1a8VKDfXKaRnafSdKBFGJ0',
    'price_1U1a8bKDfXKaRnaf3ST2XD55',
    NULL,
    NULL,
    'amnishield',
    ARRAY['policy_sync', 'managed_devices', 'per_device_pins', 'multi_device_10'],
    true,
    true
  ),
  (
    'amniquest_cloud',
    'AmniQuest Cloud & Community',
    'amniquest',
    'prod_Vo8pO4TPMiBvG4',
    'price_1UmWaLKDfXKaRnafewLpcYEX',
    'price_1UmWaLKDfXKaRnafvDFZOWG2',
    'amniquest_cloud_monthly',
    'amniquest_cloud_yearly',
    'amniquest',
    ARRAY['cloud_backup_sync', 'community_hub_circles', 'circle_nudges', 'quest_recommendations'],
    true,
    true
  )
ON CONFLICT (product_key) DO UPDATE SET
  display_name = EXCLUDED.display_name,
  app_id = EXCLUDED.app_id,
  stripe_product_id_sandbox = EXCLUDED.stripe_product_id_sandbox,
  stripe_monthly_price_id_sandbox = EXCLUDED.stripe_monthly_price_id_sandbox,
  stripe_yearly_price_id_sandbox = EXCLUDED.stripe_yearly_price_id_sandbox,
  play_monthly_product_id = EXCLUDED.play_monthly_product_id,
  play_yearly_product_id = EXCLUDED.play_yearly_product_id,
  deep_link_scheme = EXCLUDED.deep_link_scheme,
  features = EXCLUDED.features,
  is_recurring_only = EXCLUDED.is_recurring_only,
  is_active = EXCLUDED.is_active;

CREATE TABLE IF NOT EXISTS public.user_entitlements (
  id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  product_key text NOT NULL REFERENCES public.billing_products(product_key) ON UPDATE CASCADE,
  status text NOT NULL CHECK (status IN ('active', 'trialing', 'past_due', 'canceled', 'expired')),
  source text NOT NULL CHECK (source IN ('stripe', 'google_play', 'manual_grant', 'ecdsa_legacy')),
  provider_customer_id text,
  provider_subscription_id text,
  provider_product_id text,
  provider_price_id text,
  provider_purchase_token text,
  current_period_end timestamptz,
  cancel_at_period_end boolean NOT NULL DEFAULT false,
  license_key text,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT user_entitlements_user_product_unique UNIQUE (user_id, product_key)
);

CREATE INDEX IF NOT EXISTS idx_user_entitlements_product_key
  ON public.user_entitlements (product_key);

CREATE INDEX IF NOT EXISTS idx_user_entitlements_sub_id
  ON public.user_entitlements (provider_subscription_id)
  WHERE provider_subscription_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_user_entitlements_cust_id
  ON public.user_entitlements (provider_customer_id)
  WHERE provider_customer_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_user_entitlements_play_token
  ON public.user_entitlements (provider_purchase_token)
  WHERE provider_purchase_token IS NOT NULL;

DROP TRIGGER IF EXISTS trg_user_entitlements_updated_at ON public.user_entitlements;
CREATE TRIGGER trg_user_entitlements_updated_at
  BEFORE UPDATE ON public.user_entitlements
  FOR EACH ROW
  EXECUTE FUNCTION public.touch_updated_at();

ALTER TABLE public.user_entitlements ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.user_entitlements FROM PUBLIC, anon, authenticated;
GRANT SELECT ON public.user_entitlements TO authenticated;
GRANT ALL ON public.user_entitlements TO service_role;

DROP POLICY IF EXISTS "Users read own entitlements" ON public.user_entitlements;
CREATE POLICY "Users read own entitlements"
  ON public.user_entitlements
  FOR SELECT
  TO authenticated
  USING ((select auth.uid()) = user_id);

-- Preserve existing AmniShield Pro entitlements without touching amniquest_cloud
INSERT INTO public.user_entitlements (
  user_id,
  product_key,
  status,
  source,
  provider_customer_id,
  license_key
)
SELECT
  p.id,
  'amnishield_pro',
  'active',
  'ecdsa_legacy',
  p.stripe_customer_id,
  p.license_key
FROM public.profiles p
JOIN auth.users u ON u.id = p.id
WHERE p.is_premium = true
ON CONFLICT (user_id, product_key) DO NOTHING;

-- Non-exposed server-side entitlement helper for AmniQuest RPCs (3-day retry grace)
CREATE OR REPLACE FUNCTION amniquest_private.has_cloud_entitlement(p_user_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = ''
AS $$
  SELECT EXISTS (
    SELECT 1
    FROM public.user_entitlements ue
    WHERE ue.user_id = p_user_id
      AND ue.product_key = 'amniquest_cloud'
      AND (
        ue.status IN ('active', 'trialing')
        OR (
          ue.status = 'past_due'
          AND ue.current_period_end IS NOT NULL
          AND ue.current_period_end > now() - interval '3 days'
        )
      )
      AND (
        ue.current_period_end IS NULL
        OR ue.current_period_end > now() - interval '3 days'
      )
  );
$$;

REVOKE ALL ON FUNCTION amniquest_private.has_cloud_entitlement(uuid) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION amniquest_private.has_cloud_entitlement(uuid) TO service_role;
