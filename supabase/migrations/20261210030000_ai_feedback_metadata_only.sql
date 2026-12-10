-- Harden AI mismatch feedback to strictly metadata-only:
-- Disable photo uploads to amniquest-ai-feedback at the database/storage RLS layer.

DROP POLICY IF EXISTS "Users can upload own amniquest feedback images" ON storage.objects;
DROP POLICY IF EXISTS "Users can view own amniquest feedback images" ON storage.objects;

-- Keep delete policy so existing users can purge any old objects if desired,
-- and set bucket size limit to 0 to block new storage inserts unconditionally.
UPDATE storage.buckets
SET file_size_limit = 0
WHERE id = 'amniquest-ai-feedback';
