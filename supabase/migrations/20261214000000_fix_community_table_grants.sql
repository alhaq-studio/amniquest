-- Fix table-level privileges for authenticated role on Community Hub tables
GRANT USAGE ON SCHEMA amniquest TO authenticated;

GRANT SELECT ON amniquest.accountability_groups TO authenticated;
GRANT SELECT ON amniquest.accountability_members TO authenticated;
GRANT UPDATE (nudges_muted) ON amniquest.accountability_members TO authenticated;
GRANT SELECT, INSERT ON amniquest.accountability_checkins TO authenticated;
GRANT SELECT ON amniquest.accountability_nudges TO authenticated;
GRANT SELECT ON amniquest.accountability_requests TO authenticated;
GRANT SELECT, INSERT, DELETE ON amniquest.accountability_blocks TO authenticated;
GRANT SELECT, INSERT ON amniquest.accountability_reports TO authenticated;

REVOKE ALL ON amniquest.accountability_groups FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_members FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_checkins FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_nudges FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_requests FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_blocks FROM anon, PUBLIC;
REVOKE ALL ON amniquest.accountability_reports FROM anon, PUBLIC;
