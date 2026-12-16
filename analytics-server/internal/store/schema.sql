CREATE TABLE IF NOT EXISTS analytics_events (
  id BIGSERIAL PRIMARY KEY,
  client_id TEXT NOT NULL,
  platform TEXT NOT NULL,
  app_version TEXT NOT NULL,
  build TEXT,
  os_version TEXT,
  device_model TEXT,
  grade_prefix TEXT,
  student_hash TEXT,
  event_name TEXT NOT NULL,
  event_time TEXT NOT NULL,
  properties TEXT NOT NULL DEFAULT '{}',
  ip_hash TEXT,
  user_agent TEXT,
  created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_analytics_events_created_at
  ON analytics_events (created_at);

CREATE INDEX IF NOT EXISTS idx_analytics_events_created_id
  ON analytics_events (created_at, id);

CREATE TABLE IF NOT EXISTS analytics_rollup_counts (
  bucket_hour TEXT NOT NULL,
  bucket_day TEXT NOT NULL,
  metric TEXT NOT NULL,
  label TEXT NOT NULL,
  platform TEXT NOT NULL DEFAULT '',
  app_version TEXT NOT NULL DEFAULT '',
  count BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (bucket_hour, metric, label, platform, app_version)
);

CREATE INDEX IF NOT EXISTS idx_analytics_rollup_counts_metric_day
  ON analytics_rollup_counts (metric, bucket_day);

CREATE INDEX IF NOT EXISTS idx_analytics_rollup_counts_metric_hour
  ON analytics_rollup_counts (metric, bucket_hour);

CREATE TABLE IF NOT EXISTS analytics_rollup_identities (
  bucket_scope TEXT NOT NULL,
  bucket_key TEXT NOT NULL,
  metric TEXT NOT NULL,
  label TEXT NOT NULL DEFAULT '',
  platform TEXT NOT NULL DEFAULT '',
  app_version TEXT NOT NULL DEFAULT '',
  identity_type TEXT NOT NULL,
  identity_value TEXT NOT NULL,
  PRIMARY KEY (
    bucket_scope,
    bucket_key,
    metric,
    label,
    platform,
    app_version,
    identity_type,
    identity_value
  )
);

CREATE INDEX IF NOT EXISTS idx_analytics_rollup_identities_query
  ON analytics_rollup_identities (bucket_scope, metric, identity_type, bucket_key);

CREATE TABLE IF NOT EXISTS analytics_rollup_state (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL,
  updated_at TEXT NOT NULL
);
