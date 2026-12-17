package store

import (
	"bytes"
	"context"
	_ "embed"
	"encoding/json"
	"fmt"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	"github.com/jackc/pgx/v5"
	"github.com/jackc/pgx/v5/pgxpool"
	"github.com/klauspost/compress/zstd"

	"github.com/Sibuxiangx/loveace-analytics-server/internal/r2"
)

//go:embed schema.sql
var schemaSQL string

var shanghaiLoc = time.FixedZone("Asia/Shanghai", 8*3600)

type Store struct {
	pool *pgxpool.Pool
}

func Open(ctx context.Context, databaseURL string) (*Store, error) {
	cfg, err := pgxpool.ParseConfig(databaseURL)
	if err != nil {
		return nil, err
	}
	cfg.MaxConns = 12
	cfg.MinConns = 1
	pool, err := pgxpool.NewWithConfig(ctx, cfg)
	if err != nil {
		return nil, err
	}
	if err := pool.Ping(ctx); err != nil {
		pool.Close()
		return nil, err
	}
	s := &Store{pool: pool}
	if err := s.AutoMigrate(ctx); err != nil {
		pool.Close()
		return nil, err
	}
	return s, nil
}

func (s *Store) Close() {
	if s != nil && s.pool != nil {
		s.pool.Close()
	}
}

func (s *Store) AutoMigrate(ctx context.Context) error {
	_, err := s.pool.Exec(ctx, schemaSQL)
	return err
}

// ---- Models ----

type EventRow struct {
	ID          int64   `json:"id"`
	ClientID    string  `json:"client_id"`
	Platform    string  `json:"platform"`
	AppVersion  string  `json:"app_version"`
	Build       *string `json:"build"`
	OSVersion   *string `json:"os_version"`
	DeviceModel *string `json:"device_model"`
	GradePrefix *string `json:"grade_prefix"`
	StudentHash *string `json:"student_hash"`
	EventName   string  `json:"event_name"`
	EventTime   string  `json:"event_time"`
	Properties  string  `json:"properties"`
	IPHash      *string `json:"ip_hash"`
	UserAgent   *string `json:"user_agent"`
	CreatedAt   string  `json:"created_at"`
}

type RollupResult struct {
	Processed int   `json:"processed"`
	LastID    int64 `json:"lastId"`
	Ready     bool  `json:"ready"`
}

type ArchiveResult struct {
	ArchivedRows    int   `json:"archivedRows"`
	ArchivedObjects int   `json:"archivedObjects"`
	RawBytes        int64 `json:"rawBytes"`
	CompressedBytes int64 `json:"compressedBytes"`
}

type PeriodInfo struct {
	Range       string `json:"range"`
	Label       string `json:"label"`
	BucketLabel string `json:"bucketLabel"`
}

type SummaryRow struct {
	TotalEvents int64   `json:"total_events"`
	Clients     int64   `json:"clients"`
	Users       int64   `json:"users"`
	Events24h   int64   `json:"events_24h"`
	Events7d    int64   `json:"events_7d"`
	DAU         int64   `json:"dau"`
	WAU         int64   `json:"wau"`
	MAU         int64   `json:"mau"`
	LastEventAt *string `json:"last_event_at"`
}

type CountRow struct {
	Label *string `json:"label"`
	Count int64   `json:"count"`
}

type VersionRow struct {
	Platform   *string `json:"platform"`
	AppVersion *string `json:"app_version"`
	Clients    int64   `json:"clients"`
	Events     int64   `json:"events"`
}

type UsageRow struct {
	Label   *string `json:"label"`
	Count   int64   `json:"count"`
	Users   int64   `json:"users"`
	Android int64   `json:"android"`
	IOS     int64   `json:"ios"`
	Desktop int64   `json:"desktop"`
}

type TrendRow struct {
	Bucket string `json:"bucket"`
	Count  int64  `json:"count"`
	Users  int64  `json:"users"`
}

type DashboardData struct {
	Period               PeriodInfo   `json:"period"`
	Summary              SummaryRow   `json:"summary"`
	EventDistribution    []CountRow   `json:"eventDistribution"`
	PlatformDistribution []CountRow   `json:"platformDistribution"`
	GradeDistribution    []CountRow   `json:"gradeDistribution"`
	ScreenDistribution   []CountRow   `json:"screenDistribution"`
	FeatureDistribution  []CountRow   `json:"featureDistribution"`
	NormalizedUsage      []UsageRow   `json:"normalizedUsage"`
	Versions             []VersionRow `json:"versions"`
	AuthStats            []CountRow   `json:"authStats"`
	OTAStats             []CountRow   `json:"otaStats"`
	Trend                []TrendRow   `json:"trend"`
	GeneratedAt          string       `json:"generatedAt"`
}

// ---- Insert ----

func (s *Store) InsertEvents(ctx context.Context, rows []EventRow) error {
	if len(rows) == 0 {
		return nil
	}
	nowUTC := time.Now().UTC().Format("2006-01-02 15:04:05")
	batch := &pgx.Batch{}
	for _, r := range rows {
		created := r.CreatedAt
		if created == "" {
			created = nowUTC
		}
		props := r.Properties
		if props == "" {
			props = "{}"
		}
		batch.Queue(`
			INSERT INTO analytics_events (
				client_id, platform, app_version, build, os_version, device_model,
				grade_prefix, student_hash, event_name, event_time, properties,
				ip_hash, user_agent, created_at
			) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14)
		`,
			r.ClientID, r.Platform, r.AppVersion, r.Build, r.OSVersion, r.DeviceModel,
			r.GradePrefix, r.StudentHash, r.EventName, r.EventTime, props,
			r.IPHash, r.UserAgent, created,
		)
	}
	br := s.pool.SendBatch(ctx, batch)
	defer br.Close()
	for range rows {
		if _, err := br.Exec(); err != nil {
			return err
		}
	}
	return nil
}

// ---- State ----

func (s *Store) GetState(ctx context.Context, key string) (string, error) {
	var val string
	err := s.pool.QueryRow(ctx, `SELECT value FROM analytics_rollup_state WHERE key = $1`, key).Scan(&val)
	if err == pgx.ErrNoRows {
		return "", nil
	}
	return val, err
}

func (s *Store) GetInt64State(ctx context.Context, key string, fallback int64) (int64, error) {
	v, err := s.GetState(ctx, key)
	if err != nil || v == "" {
		return fallback, err
	}
	n, perr := strconv.ParseInt(v, 10, 64)
	if perr != nil || n < 0 {
		return fallback, nil
	}
	return n, nil
}

func (s *Store) SetState(ctx context.Context, key, val string) error {
	now := time.Now().UTC().Format("2006-01-02 15:04:05")
	_, err := s.pool.Exec(ctx, `
		INSERT INTO analytics_rollup_state (key, value, updated_at)
		VALUES ($1, $2, $3)
		ON CONFLICT (key) DO UPDATE SET value = EXCLUDED.value, updated_at = EXCLUDED.updated_at
	`, key, val, now)
	return err
}

// ---- Rollup ----

type rollupCountKey struct {
	bucketHour, metric, label, platform, appVersion string
}

type rollupCountVal struct {
	bucketHour, bucketDay, metric, label, platform, appVersion string
	count                                                      int64
}

type rollupIdentVal struct {
	bucketScope, bucketKey, metric, label, platform, appVersion, identityType, identityValue string
}

func (s *Store) RollupEvents(ctx context.Context, batchSize, maxBatches int) (RollupResult, error) {
	if batchSize <= 0 || batchSize > 50000 {
		batchSize = 5000
	}
	if maxBatches <= 0 {
		maxBatches = 20
	}
	if flag, _ := s.GetState(ctx, "maintenance:local_backfill"); flag == "1" {
		lastID, _ := s.GetInt64State(ctx, "rollup:last_event_id", 0)
		return RollupResult{LastID: lastID, Ready: false}, nil
	}
	lastID, err := s.GetInt64State(ctx, "rollup:last_event_id", 0)
	if err != nil {
		return RollupResult{}, err
	}
	processed := 0
	ready := false

	for i := 0; i < maxBatches; i++ {
		rows, err := s.queryEventsAfter(ctx, lastID, batchSize)
		if err != nil {
			return RollupResult{Processed: processed, LastID: lastID, Ready: ready}, err
		}
		if len(rows) == 0 {
			_ = s.SetState(ctx, "rollup:ready", "1")
			return RollupResult{Processed: processed, LastID: lastID, Ready: true}, nil
		}

		counts, idents := aggregateRows(rows)
		if err := s.writeRollupBatch(ctx, counts, idents); err != nil {
			return RollupResult{Processed: processed, LastID: lastID, Ready: ready}, err
		}

		lastID = rows[len(rows)-1].ID
		processed += len(rows)
		maxCreated := ""
		for _, r := range rows {
			if r.CreatedAt > maxCreated {
				maxCreated = r.CreatedAt
			}
		}
		if err := s.SetState(ctx, "rollup:last_event_id", strconv.FormatInt(lastID, 10)); err != nil {
			return RollupResult{Processed: processed, LastID: lastID}, err
		}
		if maxCreated != "" {
			_ = s.SetState(ctx, "rollup:last_event_at", maxCreated)
		}
		if len(rows) < batchSize {
			_ = s.SetState(ctx, "rollup:ready", "1")
			ready = true
			break
		}
	}
	return RollupResult{Processed: processed, LastID: lastID, Ready: ready}, nil
}

func (s *Store) queryEventsAfter(ctx context.Context, lastID int64, limit int) ([]EventRow, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT id, client_id, platform, app_version, build, os_version, device_model,
		       grade_prefix, student_hash, event_name, event_time, properties,
		       ip_hash, user_agent, created_at
		FROM analytics_events
		WHERE id > $1
		ORDER BY id ASC
		LIMIT $2
	`, lastID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []EventRow
	for rows.Next() {
		var r EventRow
		if err := rows.Scan(
			&r.ID, &r.ClientID, &r.Platform, &r.AppVersion, &r.Build, &r.OSVersion, &r.DeviceModel,
			&r.GradePrefix, &r.StudentHash, &r.EventName, &r.EventTime, &r.Properties,
			&r.IPHash, &r.UserAgent, &r.CreatedAt,
		); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

func aggregateRows(rows []EventRow) ([]rollupCountVal, []rollupIdentVal) {
	countsMap := make(map[rollupCountKey]*rollupCountVal, len(rows))
	identsMap := make(map[rollupIdentVal]struct{}, len(rows)*2)

	addCount := func(day, hour, metric, label, platform, appVersion string) {
		k := rollupCountKey{hour, metric, label, platform, appVersion}
		if cur, ok := countsMap[k]; ok {
			cur.count++
		} else {
			countsMap[k] = &rollupCountVal{hour, day, metric, label, platform, appVersion, 1}
		}
	}
	addIdent := func(scope, key, metric, label, platform, appVersion, idType, idVal string) {
		v := cleanLabel(idVal)
		if v == "" {
			return
		}
		identsMap[rollupIdentVal{scope, key, metric, label, platform, appVersion, idType, v}] = struct{}{}
	}

	for _, row := range rows {
		day, hour := shanghaiBuckets(row.CreatedAt)
		platform := cleanLabel(row.Platform)
		appVersion := cleanLabel(row.AppVersion)
		eventName := cleanLabel(row.EventName)
		props := parseProps(row.Properties)
		screen := stringProp(props, "screen")
		feature := stringProp(props, "feature")
		action := stringProp(props, "action")
		normalized := NormalizedUsageLabel(row.EventName, screen, feature, action)

		addCount(day, hour, "total", "", "", "")
		addCount(day, hour, "event", eventName, "", "")
		addCount(day, hour, "version", "", platform, appVersion)
		if screen != "" {
			addCount(day, hour, "screen", screen, "", "")
		}
		if feature != "" {
			addCount(day, hour, "feature", feature, "", "")
		}
		if normalized != "" {
			addCount(day, hour, "normalized", normalized, platform, "")
		}
		if isAuthEvent(eventName) {
			addCount(day, hour, "auth", eventName, "", "")
		}
		if isOtaEvent(eventName) {
			addCount(day, hour, "ota", eventName, "", "")
		}
		if row.ClientID != "" {
			addIdent("day", day, "total", "", "", "", "client", row.ClientID)
			addIdent("day", day, "version", "", platform, appVersion, "client", row.ClientID)
		}
		if row.StudentHash != nil && *row.StudentHash != "" {
			sh := *row.StudentHash
			addIdent("day", day, "total", "", "", "", "user", sh)
			addIdent("hour", hour, "trend", "", "", "", "user", sh)
			addIdent("day", day, "platform", platform, platform, "", "user", sh)
			if eventName == "login_success" && row.GradePrefix != nil && *row.GradePrefix != "" {
				addIdent("day", day, "grade", cleanLabel(*row.GradePrefix), "", "", "user", sh)
			}
			if normalized != "" {
				addIdent("day", day, "normalized", normalized, platform, "", "user", sh)
			}
		}
	}

	counts := make([]rollupCountVal, 0, len(countsMap))
	for _, v := range countsMap {
		counts = append(counts, *v)
	}
	idents := make([]rollupIdentVal, 0, len(identsMap))
	for k := range identsMap {
		idents = append(idents, k)
	}
	return counts, idents
}

func (s *Store) writeRollupBatch(ctx context.Context, counts []rollupCountVal, idents []rollupIdentVal) error {
	tx, err := s.pool.Begin(ctx)
	if err != nil {
		return err
	}
	defer tx.Rollback(ctx)

	const chunkSize = 500
	for start := 0; start < len(counts); start += chunkSize {
		end := start + chunkSize
		if end > len(counts) {
			end = len(counts)
		}
		b := &pgx.Batch{}
		for _, c := range counts[start:end] {
			b.Queue(`
				INSERT INTO analytics_rollup_counts (
					bucket_hour, bucket_day, metric, label, platform, app_version, count
				) VALUES ($1,$2,$3,$4,$5,$6,$7)
				ON CONFLICT (bucket_hour, metric, label, platform, app_version)
				DO UPDATE SET count = analytics_rollup_counts.count + EXCLUDED.count
			`, c.bucketHour, c.bucketDay, c.metric, c.label, c.platform, c.appVersion, c.count)
		}
		br := tx.SendBatch(ctx, b)
		for range counts[start:end] {
			if _, err := br.Exec(); err != nil {
				br.Close()
				return err
			}
		}
		br.Close()
	}

	for start := 0; start < len(idents); start += chunkSize {
		end := start + chunkSize
		if end > len(idents) {
			end = len(idents)
		}
		b := &pgx.Batch{}
		for _, id := range idents[start:end] {
			b.Queue(`
				INSERT INTO analytics_rollup_identities (
					bucket_scope, bucket_key, metric, label, platform, app_version,
					identity_type, identity_value
				) VALUES ($1,$2,$3,$4,$5,$6,$7,$8)
				ON CONFLICT DO NOTHING
			`, id.bucketScope, id.bucketKey, id.metric, id.label, id.platform, id.appVersion, id.identityType, id.identityValue)
		}
		br := tx.SendBatch(ctx, b)
		for range idents[start:end] {
			if _, err := br.Exec(); err != nil {
				br.Close()
				return err
			}
		}
		br.Close()
	}

	return tx.Commit(ctx)
}

// ---- Daily zstd Cold Archive to R2 ----

func (s *Store) ArchiveOldEventsZstd(ctx context.Context, r2Client *r2.Client, bucket string, retentionDays, batchSize, maxBatches int) (ArchiveResult, error) {
	if !r2Client.Enabled() {
		return ArchiveResult{}, fmt.Errorf("r2 client not configured for archive")
	}
	ready, err := s.GetState(ctx, "rollup:ready")
	if err != nil || ready != "1" {
		return ArchiveResult{}, err
	}
	lastRollupID, err := s.GetInt64State(ctx, "rollup:last_event_id", 0)
	if err != nil || lastRollupID <= 0 {
		return ArchiveResult{}, err
	}
	if batchSize <= 0 {
		batchSize = 50000
	}
	if maxBatches <= 0 {
		maxBatches = 20
	}
	cutoff := time.Now().UTC().Add(-time.Duration(retentionDays) * 24 * time.Hour).Format("2006-01-02 15:04:05")

	enc, err := zstd.NewWriter(nil, zstd.WithEncoderLevel(zstd.SpeedBetterCompression))
	if err != nil {
		return ArchiveResult{}, err
	}
	defer enc.Close()

	var res ArchiveResult
	for i := 0; i < maxBatches; i++ {
		rows, err := s.queryArchivableEvents(ctx, cutoff, lastRollupID, batchSize)
		if err != nil {
			return res, err
		}
		if len(rows) == 0 {
			return res, nil
		}

		// Group rows by created_day so each R2 object sits cleanly under created_day=YYYY-MM-DD
		byDay := map[string][]EventRow{}
		for _, r := range rows {
			day := cutoff[:10]
			if len(r.CreatedAt) >= 10 {
				day = r.CreatedAt[:10]
			}
			byDay[day] = append(byDay[day], r)
		}
		days := make([]string, 0, len(byDay))
		for d := range byDay {
			days = append(days, d)
		}
		sort.Strings(days)

		for _, day := range days {
			dayRows := byDay[day]
			var rawBuf bytes.Buffer
			for _, r := range dayRows {
				b, merr := json.Marshal(r)
				if merr != nil {
					return res, merr
				}
				rawBuf.Write(b)
				rawBuf.WriteByte('\n')
			}
			rawBytes := rawBuf.Bytes()
			compressed := enc.EncodeAll(rawBytes, make([]byte, 0, len(rawBytes)/10))

			firstID := dayRows[0].ID
			lastID := dayRows[len(dayRows)-1].ID
			key := fmt.Sprintf("raw-events/created_day=%s/events_%s_%d_%d.ndjson.zst", day, day, firstID, lastID)

			if err := r2Client.PutObject(ctx, bucket, key, "application/zstd", compressed); err != nil {
				return res, err
			}

			ids := make([]int64, len(dayRows))
			for idx, r := range dayRows {
				ids[idx] = r.ID
			}
			if _, err := s.pool.Exec(ctx, `DELETE FROM analytics_events WHERE id = ANY($1)`, ids); err != nil {
				return res, err
			}

			res.ArchivedRows += len(dayRows)
			res.ArchivedObjects++
			res.RawBytes += int64(len(rawBytes))
			res.CompressedBytes += int64(len(compressed))
		}

		if len(rows) < batchSize {
			break
		}
	}
	return res, nil
}

func (s *Store) queryArchivableEvents(ctx context.Context, cutoff string, lastRollupID int64, limit int) ([]EventRow, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT id, client_id, platform, app_version, build, os_version, device_model,
		       grade_prefix, student_hash, event_name, event_time, properties,
		       ip_hash, user_agent, created_at
		FROM analytics_events
		WHERE created_at < $1 AND id <= $2
		ORDER BY id ASC
		LIMIT $3
	`, cutoff, lastRollupID, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []EventRow
	for rows.Next() {
		var r EventRow
		if err := rows.Scan(
			&r.ID, &r.ClientID, &r.Platform, &r.AppVersion, &r.Build, &r.OSVersion, &r.DeviceModel,
			&r.GradePrefix, &r.StudentHash, &r.EventName, &r.EventTime, &r.Properties,
			&r.IPHash, &r.UserAgent, &r.CreatedAt,
		); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

// ---- BI Dashboard Queries (Rollup) ----

func (s *Store) LoadDashboardData(ctx context.Context, periodRange string) (DashboardData, error) {
	now := time.Now().UTC()
	pInfo := periodInfo(periodRange)
	startDay := shanghaiPeriodStartDay(now, periodRange)
	dayStart := shanghaiPeriodStartDay(now, "day")
	weekStart := shanghaiPeriodStartDay(now, "week")
	monthStart := shanghaiPeriodStartDay(now, "month")
	last24Hour := now.In(shanghaiLoc).Add(-23 * time.Hour).Format("2006-01-02 15")

	var (
		wg            sync.WaitGroup
		mu            sync.Mutex
		firstErr      error
		lastEventUTC  string
		totalEvents   int64
		clients       int64
		users         int64
		events24h     int64
		events7d      int64
		dau, wau, mau int64
		eventDist     []CountRow
		platformDist  []CountRow
		gradeDist     []CountRow
		screenDist    []CountRow
		featureDist   []CountRow
		normUsage     []UsageRow
		versions      []VersionRow
		authStats     []CountRow
		otaStats      []CountRow
		trend         []TrendRow
	)

	setErr := func(err error) {
		if err == nil {
			return
		}
		mu.Lock()
		if firstErr == nil {
			firstErr = err
		}
		mu.Unlock()
	}

	run := func(fn func() error) {
		wg.Add(1)
		go func() {
			defer wg.Done()
			setErr(fn())
		}()
	}

	run(func() error { var err error; lastEventUTC, err = s.GetState(ctx, "rollup:last_event_at"); return err })
	run(func() error { var err error; totalEvents, err = s.rollupCountSum(ctx, "total", startDay); return err })
	run(func() error { var err error; clients, err = s.rollupIdentityDistinct(ctx, "total", "client", startDay); return err })
	run(func() error { var err error; users, err = s.rollupIdentityDistinct(ctx, "total", "user", startDay); return err })
	run(func() error { var err error; events24h, err = s.rollupHourlyCountSum(ctx, "total", last24Hour); return err })
	run(func() error { var err error; events7d, err = s.rollupCountSum(ctx, "total", weekStart); return err })
	run(func() error { var err error; dau, err = s.rollupIdentityDistinct(ctx, "total", "user", dayStart); return err })
	run(func() error { var err error; wau, err = s.rollupIdentityDistinct(ctx, "total", "user", weekStart); return err })
	run(func() error { var err error; mau, err = s.rollupIdentityDistinct(ctx, "total", "user", monthStart); return err })
	run(func() error { var err error; eventDist, err = s.rollupCountRows(ctx, "event", 8, startDay); return err })
	run(func() error { var err error; platformDist, err = s.rollupIdentityRows(ctx, "platform", 4, startDay); return err })
	run(func() error { var err error; gradeDist, err = s.rollupIdentityRows(ctx, "grade", 8, startDay); return err })
	run(func() error { var err error; screenDist, err = s.rollupCountRows(ctx, "screen", 8, startDay); return err })
	run(func() error { var err error; featureDist, err = s.rollupCountRows(ctx, "feature", 8, startDay); return err })
	run(func() error { var err error; normUsage, err = s.rollupNormalizedUsageRows(ctx, 10, startDay); return err })
	run(func() error { var err error; versions, err = s.rollupVersionRows(ctx, 6, startDay); return err })
	run(func() error { var err error; authStats, err = s.rollupCountRows(ctx, "auth", 8, startDay); return err })
	run(func() error { var err error; otaStats, err = s.rollupCountRows(ctx, "ota", 8, startDay); return err })
	run(func() error { var err error; trend, err = s.rollupTrendRows(ctx, periodRange, startDay); return err })

	wg.Wait()
	if firstErr != nil {
		return DashboardData{}, firstErr
	}

	var lastEventAt *string
	if lastEventUTC != "" {
		sh := utcSQLToShanghai(lastEventUTC)
		lastEventAt = &sh
	}

	return DashboardData{
		Period: pInfo,
		Summary: SummaryRow{
			TotalEvents: totalEvents,
			Clients:     clients,
			Users:       users,
			Events24h:   events24h,
			Events7d:    events7d,
			DAU:         dau,
			WAU:         wau,
			MAU:         mau,
			LastEventAt: lastEventAt,
		},
		EventDistribution:    nonNil(eventDist),
		PlatformDistribution: nonNil(platformDist),
		GradeDistribution:    nonNil(gradeDist),
		ScreenDistribution:   nonNil(screenDist),
		FeatureDistribution:  nonNil(featureDist),
		NormalizedUsage:      nonNil(normUsage),
		Versions:             nonNil(versions),
		AuthStats:            nonNil(authStats),
		OTAStats:             nonNil(otaStats),
		Trend:                nonNil(trend),
		GeneratedAt:          now.Format("2006-01-02T15:04:05.000Z"),
	}, nil
}

func nonNil[T any](s []T) []T {
	if s == nil {
		return []T{}
	}
	return s
}

func (s *Store) rollupCountSum(ctx context.Context, metric, startDay string) (int64, error) {
	var n int64
	err := s.pool.QueryRow(ctx, `SELECT COALESCE(SUM(count), 0) FROM analytics_rollup_counts WHERE metric = $1 AND bucket_day >= $2`, metric, startDay).Scan(&n)
	return n, err
}

func (s *Store) rollupHourlyCountSum(ctx context.Context, metric, startHour string) (int64, error) {
	var n int64
	err := s.pool.QueryRow(ctx, `SELECT COALESCE(SUM(count), 0) FROM analytics_rollup_counts WHERE metric = $1 AND bucket_hour >= $2`, metric, startHour).Scan(&n)
	return n, err
}

func (s *Store) rollupIdentityDistinct(ctx context.Context, metric, idType, startDay string) (int64, error) {
	var n int64
	err := s.pool.QueryRow(ctx, `
		SELECT COUNT(DISTINCT identity_value)
		FROM analytics_rollup_identities
		WHERE bucket_scope = 'day' AND metric = $1 AND identity_type = $2 AND bucket_key >= $3
	`, metric, idType, startDay).Scan(&n)
	return n, err
}

func (s *Store) rollupCountRows(ctx context.Context, metric string, limit int, startDay string) ([]CountRow, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT NULLIF(label, '') AS label, SUM(count) AS count
		FROM analytics_rollup_counts
		WHERE metric = $1 AND bucket_day >= $2 AND label <> ''
		GROUP BY label
		ORDER BY count DESC, label ASC
		LIMIT $3
	`, metric, startDay, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CountRow
	for rows.Next() {
		var r CountRow
		if err := rows.Scan(&r.Label, &r.Count); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

func (s *Store) rollupIdentityRows(ctx context.Context, metric string, limit int, startDay string) ([]CountRow, error) {
	rows, err := s.pool.Query(ctx, `
		SELECT NULLIF(label, '') AS label, COUNT(DISTINCT identity_value) AS count
		FROM analytics_rollup_identities
		WHERE bucket_scope = 'day' AND metric = $1 AND identity_type = 'user' AND bucket_key >= $2 AND label <> ''
		GROUP BY label
		ORDER BY count DESC, label ASC
		LIMIT $3
	`, metric, startDay, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []CountRow
	for rows.Next() {
		var r CountRow
		if err := rows.Scan(&r.Label, &r.Count); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

func (s *Store) rollupVersionRows(ctx context.Context, limit int, startDay string) ([]VersionRow, error) {
	rows, err := s.pool.Query(ctx, `
		WITH events AS (
			SELECT platform, app_version, SUM(count) AS events
			FROM analytics_rollup_counts
			WHERE metric = 'version' AND bucket_day >= $1
			GROUP BY platform, app_version
		), clients AS (
			SELECT platform, app_version, COUNT(DISTINCT identity_value) AS clients
			FROM analytics_rollup_identities
			WHERE bucket_scope = 'day' AND metric = 'version' AND identity_type = 'client' AND bucket_key >= $2
			GROUP BY platform, app_version
		)
		SELECT events.platform, events.app_version, COALESCE(clients.clients, 0) AS clients, events.events
		FROM events
		LEFT JOIN clients ON clients.platform = events.platform AND clients.app_version = events.app_version
		ORDER BY events.events DESC, events.platform ASC, events.app_version DESC
		LIMIT $3
	`, startDay, startDay, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []VersionRow
	for rows.Next() {
		var r VersionRow
		if err := rows.Scan(&r.Platform, &r.AppVersion, &r.Clients, &r.Events); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

func (s *Store) rollupNormalizedUsageRows(ctx context.Context, limit int, startDay string) ([]UsageRow, error) {
	rows, err := s.pool.Query(ctx, `
		WITH events AS (
			SELECT
				label,
				SUM(count) AS count,
				SUM(CASE WHEN platform = 'android' THEN count ELSE 0 END) AS android,
				SUM(CASE WHEN platform = 'ios' THEN count ELSE 0 END) AS ios,
				SUM(CASE WHEN platform IN ('windows', 'macos', 'linux', 'desktop') THEN count ELSE 0 END) AS desktop
			FROM analytics_rollup_counts
			WHERE metric = 'normalized' AND bucket_day >= $1 AND label <> ''
			GROUP BY label
		), users AS (
			SELECT label, COUNT(DISTINCT identity_value) AS users
			FROM analytics_rollup_identities
			WHERE bucket_scope = 'day' AND metric = 'normalized' AND identity_type = 'user' AND bucket_key >= $2 AND label <> ''
			GROUP BY label
		)
		SELECT NULLIF(events.label, '') AS label, events.count, COALESCE(users.users, 0) AS users,
		       events.android, events.ios, events.desktop
		FROM events
		LEFT JOIN users ON users.label = events.label
		ORDER BY users DESC, count DESC, label ASC
		LIMIT $3
	`, startDay, startDay, limit)
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []UsageRow
	for rows.Next() {
		var r UsageRow
		if err := rows.Scan(&r.Label, &r.Count, &r.Users, &r.Android, &r.IOS, &r.Desktop); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

func (s *Store) rollupTrendRows(ctx context.Context, periodRange, startDay string) ([]TrendRow, error) {
	var (
		rows pgx.Rows
		err  error
	)
	if periodRange == "day" {
		startHour := startDay + " 00"
		rows, err = s.pool.Query(ctx, `
			WITH events AS (
				SELECT bucket_hour AS bucket_key, SUBSTRING(bucket_hour FROM 12 FOR 2) || ':00' AS bucket, SUM(count) AS count
				FROM analytics_rollup_counts
				WHERE metric = 'total' AND bucket_hour >= $1
				GROUP BY bucket_hour
			), users AS (
				SELECT bucket_key, COUNT(DISTINCT identity_value) AS users
				FROM analytics_rollup_identities
				WHERE bucket_scope = 'hour' AND metric = 'trend' AND identity_type = 'user' AND bucket_key >= $2
				GROUP BY bucket_key
			)
			SELECT events.bucket, events.count, COALESCE(users.users, 0) AS users
			FROM events
			LEFT JOIN users ON users.bucket_key = events.bucket_key
			ORDER BY events.bucket_key ASC
		`, startHour, startHour)
	} else {
		rows, err = s.pool.Query(ctx, `
			WITH events AS (
				SELECT bucket_day AS bucket, SUM(count) AS count
				FROM analytics_rollup_counts
				WHERE metric = 'total' AND bucket_day >= $1
				GROUP BY bucket_day
			), users AS (
				SELECT bucket_key AS bucket, COUNT(DISTINCT identity_value) AS users
				FROM analytics_rollup_identities
				WHERE bucket_scope = 'day' AND metric = 'total' AND identity_type = 'user' AND bucket_key >= $2
				GROUP BY bucket_key
			)
			SELECT events.bucket, events.count, COALESCE(users.users, 0) AS users
			FROM events
			LEFT JOIN users ON users.bucket = events.bucket
			ORDER BY events.bucket ASC
		`, startDay, startDay)
	}
	if err != nil {
		return nil, err
	}
	defer rows.Close()
	var out []TrendRow
	for rows.Next() {
		var r TrendRow
		if err := rows.Scan(&r.Bucket, &r.Count, &r.Users); err != nil {
			return nil, err
		}
		out = append(out, r)
	}
	return out, rows.Err()
}

// ---- Helpers ----

func periodInfo(r string) PeriodInfo {
	switch r {
	case "week":
		return PeriodInfo{Range: "week", Label: "近 7 天", BucketLabel: "DAY"}
	case "month":
		return PeriodInfo{Range: "month", Label: "本月", BucketLabel: "DAY"}
	default:
		return PeriodInfo{Range: "day", Label: "今日", BucketLabel: "HOUR"}
	}
}

func shanghaiPeriodStartDay(nowUTC time.Time, r string) string {
	sh := nowUTC.In(shanghaiLoc)
	switch r {
	case "week":
		return sh.AddDate(0, 0, -6).Format("2006-01-02")
	case "month":
		return sh.Format("2006-01") + "-01"
	default:
		return sh.Format("2006-01-02")
	}
}

func parseUTCTimestamp(value string) time.Time {
	if strings.Contains(value, "T") {
		if t, err := time.Parse(time.RFC3339Nano, value); err == nil {
			return t.UTC()
		}
		if t, err := time.Parse("2006-01-02T15:04:05", value); err == nil {
			return t.UTC()
		}
	}
	if t, err := time.Parse("2006-01-02 15:04:05", value); err == nil {
		return t.UTC()
	}
	return time.Now().UTC()
}

func shanghaiBuckets(createdAtUTC string) (day, hour string) {
	sh := parseUTCTimestamp(createdAtUTC).In(shanghaiLoc)
	return sh.Format("2006-01-02"), sh.Format("2006-01-02 15")
}

func utcSQLToShanghai(value string) string {
	return parseUTCTimestamp(value).In(shanghaiLoc).Format("2006-01-02 15:04:05")
}

func cleanLabel(v string) string {
	v = strings.TrimSpace(strings.ReplaceAll(v, "\x1f", ""))
	if len(v) > 128 {
		v = v[:128]
	}
	return v
}

func parseProps(raw string) map[string]any {
	var m map[string]any
	if err := json.Unmarshal([]byte(raw), &m); err != nil || m == nil {
		return map[string]any{}
	}
	return m
}

func stringProp(m map[string]any, k string) string {
	if s, ok := m[k].(string); ok {
		return cleanLabel(s)
	}
	return ""
}

func isAuthEvent(name string) bool {
	switch name {
	case "login_success", "login_failed", "session_expired", "session_reconnect_success", "session_reconnect_failed":
		return true
	}
	return false
}

func isOtaEvent(name string) bool {
	return name == "ota_check" || name == "ota_update_click"
}

var screenLabelMap = map[string]string{
	"HomeRoute":     "查看首页",
	"首页":            "查看首页",
	"AACRoute":      "查看爱安财",
	"爱安财":           "查看爱安财",
	"MoreRoute":     "查看更多",
	"更多":            "查看更多",
	"SettingsRoute": "查看我的",
	"我的":            "查看我的",
	"设置":            "查看我的",
	"成绩查询":          "查看成绩查询",
	"学期成绩":          "查看成绩查询",
	"考试安排":          "查看考试安排",
	"课表查询":          "查看课表查询",
	"课程表":           "查看课表查询",
	"学期课表":          "查看课表查询",
	"培养方案":          "查看培养方案",
	"自动教师评价":        "查看教师评价",
	"教师评价":          "查看教师评价",
	"自动评教":          "查看教师评价",
	"一卡通":           "查看一卡通",
	"电费查询":          "查看电费查询",
	"宿舍电费":          "查看电费查询",
	"零星维修":          "查看零星维修",
	"报修":            "查看零星维修",
	"宿舍门卡":          "查看宿舍门卡",
	"门卡":            "查看宿舍门卡",
	"竞赛信息":          "查看竞赛信息",
	"竞赛获奖":          "查看竞赛信息",
	"劳动俱乐部":         "查看劳动俱乐部",
}

var featureLabelMap = map[string]string{
	"成绩查询":   "成绩查询",
	"学期成绩":   "成绩查询",
	"考试安排":   "考试安排",
	"课表查询":   "课表查询",
	"课程表":    "课表查询",
	"学期课表":   "课表查询",
	"培养方案":   "培养方案",
	"自动教师评价": "教师评价",
	"教师评价":   "教师评价",
	"自动评教":   "教师评价",
	"一卡通":    "一卡通",
	"电费查询":   "电费查询",
	"宿舍电费":   "电费查询",
	"零星维修":   "零星维修",
	"报修":     "零星维修",
	"宿舍门卡":   "宿舍门卡",
	"门卡":     "宿舍门卡",
	"竞赛信息":   "竞赛信息",
	"竞赛获奖":   "竞赛信息",
	"劳动俱乐部":  "劳动俱乐部",
	"学业分析":   "学业分析",
}

func NormalizedUsageLabel(eventName, screen, feature, action string) string {
	switch eventName {
	case "screen_view":
		if screen == "" {
			return ""
		}
		if lbl, ok := screenLabelMap[screen]; ok {
			return lbl
		}
		return "查看" + screen
	case "feature_action":
		if feature == "auth" && action == "logout" {
			return "退出登录"
		}
		if feature == "" {
			return ""
		}
		if lbl, ok := featureLabelMap[feature]; ok {
			return lbl
		}
		return feature
	default:
		return ""
	}
}
