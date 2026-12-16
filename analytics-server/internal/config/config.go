package config

import (
	"fmt"
	"os"
	"strconv"
	"strings"
)

type Config struct {
	Addr                    string
	DatabaseURL             string
	APIKey                  string
	SigningSecret           string
	IPHashSalt              string
	CloudflareAccountID     string
	CloudflareAPIToken      string
	ArchiveBucket           string
	DiagnosticsBucket       string
	DiagnosticsPublicBase   string
	MaxBodyBytes            int64
	MaxEventsPerRequest     int
	NonceTTLSeconds         int64
	RateLimitPerMinute      int
	TimestampSkewSeconds    int64
	BICacheTTLSeconds       int
	RawRetentionDays        int
	RollupBatchSize         int
	RollupMaxBatches        int
	ArchiveBatchSize        int
	ArchiveMaxBatches       int
	RollupIntervalMinutes   int
	DailyArchiveHourCST     int
	DailyArchiveMinuteCST   int
}

func Load() (Config, error) {
	c := Config{
		Addr:                  envStr("ANALYTICS_ADDR", ":8081"),
		DatabaseURL:           os.Getenv("ANALYTICS_DATABASE_URL"),
		APIKey:                os.Getenv("ANALYTICS_API_KEY"),
		SigningSecret:         os.Getenv("ANALYTICS_SIGNING_SECRET"),
		IPHashSalt:            os.Getenv("ANALYTICS_IP_HASH_SALT"),
		CloudflareAccountID:   os.Getenv("CLOUDFLARE_ACCOUNT_ID"),
		CloudflareAPIToken:    os.Getenv("CLOUDFLARE_API_TOKEN"),
		ArchiveBucket:         envStr("ANALYTICS_ARCHIVE_BUCKET", "loveace-analytics-archive"),
		DiagnosticsBucket:     envStr("ANALYTICS_DIAGNOSTICS_BUCKET", "loveace-diagnostics"),
		DiagnosticsPublicBase: strings.TrimRight(envStr("ANALYTICS_DIAGNOSTICS_PUBLIC_BASE", "https://diagnostics.loveace.top"), "/"),
		MaxBodyBytes:          int64(envInt("MAX_BODY_BYTES", 32768)),
		MaxEventsPerRequest:   envInt("MAX_EVENTS_PER_REQUEST", 50),
		NonceTTLSeconds:       int64(envInt("NONCE_TTL_SECONDS", 600)),
		RateLimitPerMinute:    envInt("RATE_LIMIT_PER_MINUTE", 60),
		TimestampSkewSeconds:  int64(envInt("TIMESTAMP_SKEW_SECONDS", 300)),
		BICacheTTLSeconds:     envInt("BI_CACHE_TTL_SECONDS", 60),
		RawRetentionDays:      envInt("RAW_RETENTION_DAYS", 1),
		RollupBatchSize:       envInt("ROLLUP_BATCH_SIZE", 5000),
		RollupMaxBatches:      envInt("ROLLUP_MAX_BATCHES", 20),
		ArchiveBatchSize:      envInt("ARCHIVE_BATCH_SIZE", 50000),
		ArchiveMaxBatches:     envInt("ARCHIVE_MAX_BATCHES", 20),
		RollupIntervalMinutes: envInt("ROLLUP_INTERVAL_MINUTES", 5),
		DailyArchiveHourCST:   envInt("DAILY_ARCHIVE_HOUR_CST", 3),
		DailyArchiveMinuteCST: envInt("DAILY_ARCHIVE_MINUTE_CST", 30),
	}
	if c.DatabaseURL == "" {
		return c, fmt.Errorf("ANALYTICS_DATABASE_URL is required")
	}
	return c, nil
}

func envStr(key, fallback string) string {
	if v := strings.TrimSpace(os.Getenv(key)); v != "" {
		return v
	}
	return fallback
}

func envInt(key string, fallback int) int {
	v := strings.TrimSpace(os.Getenv(key))
	if v == "" {
		return fallback
	}
	n, err := strconv.Atoi(v)
	if err != nil || n < 0 {
		return fallback
	}
	return n
}
