-- Remove legacy A1 behavior analytics tables. Historical migrations remain unchanged.
DROP TABLE IF EXISTS user_segment_rel;
DROP TABLE IF EXISTS user_segment;
DROP TABLE IF EXISTS user_profile;
DROP TABLE IF EXISTS realtime_metric;
DROP TABLE IF EXISTS user_session;
DROP TABLE IF EXISTS behavior_event;
DROP TABLE IF EXISTS behavior_user;
