package main

import (
	"context"
	"errors"
	"log"
	"net/http"
	"os/signal"
	"syscall"
	"time"

	"github.com/Sibuxiangx/loveace-analytics-server/internal/config"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/r2"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/server"
	"github.com/Sibuxiangx/loveace-analytics-server/internal/store"
)

var shanghaiLoc = time.FixedZone("Asia/Shanghai", 8*3600)

func main() {
	cfg, err := config.Load()
	if err != nil {
		log.Fatalf("config: %v", err)
	}

	ctx, stop := signal.NotifyContext(context.Background(), syscall.SIGINT, syscall.SIGTERM)
	defer stop()

	st, err := store.Open(ctx, cfg.DatabaseURL)
	if err != nil {
		log.Fatalf("database: %v", err)
	}
	defer st.Close()

	r2Client := r2.New(cfg.CloudflareAccountID, cfg.CloudflareAPIToken)
	srv := server.New(cfg, st, r2Client)

	go srv.StartJanitor(ctx)
	go runRollupLoop(ctx, cfg, srv)
	go runDailyArchiveLoop(ctx, cfg, srv)

	httpSrv := &http.Server{
		Addr:              cfg.Addr,
		Handler:           srv.Handler(),
		ReadHeaderTimeout: 10 * time.Second,
		ReadTimeout:       30 * time.Second,
		WriteTimeout:      60 * time.Second,
		IdleTimeout:       120 * time.Second,
	}

	go func() {
		log.Printf("loveace-analytics listening on %s (r2_enabled=%v)", cfg.Addr, r2Client.Enabled())
		if err := httpSrv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Fatalf("listen: %v", err)
		}
	}()

	<-ctx.Done()
	shutCtx, cancel := context.WithTimeout(context.Background(), 10*time.Second)
	defer cancel()
	_ = httpSrv.Shutdown(shutCtx)
}

func runRollupLoop(ctx context.Context, cfg config.Config, srv *server.Server) {
	interval := time.Duration(cfg.RollupIntervalMinutes) * time.Minute
	if interval <= 0 {
		interval = 5 * time.Minute
	}
	t := time.NewTicker(interval)
	defer t.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case <-t.C:
			rctx, cancel := context.WithTimeout(ctx, 2*time.Minute)
			res, _, err := srv.RunMaintenance(rctx, cfg.RollupBatchSize, cfg.RollupMaxBatches, false, cfg.RawRetentionDays, cfg.ArchiveBatchSize, cfg.ArchiveMaxBatches)
			cancel()
			if err != nil {
				log.Printf("scheduled rollup error: %v", err)
			} else if res.Processed > 0 {
				log.Printf("scheduled rollup processed=%d lastId=%d ready=%v", res.Processed, res.LastID, res.Ready)
			}
		}
	}
}

func runDailyArchiveLoop(ctx context.Context, cfg config.Config, srv *server.Server) {
	for {
		now := time.Now().In(shanghaiLoc)
		next := time.Date(now.Year(), now.Month(), now.Day(), cfg.DailyArchiveHourCST, cfg.DailyArchiveMinuteCST, 0, 0, shanghaiLoc)
		if !next.After(now) {
			next = next.Add(24 * time.Hour)
		}
		wait := time.Until(next)
		log.Printf("next daily zstd archive scheduled at %s (in %s)", next.Format(time.RFC3339), wait.Round(time.Second))
		timer := time.NewTimer(wait)
		select {
		case <-ctx.Done():
			timer.Stop()
			return
		case <-timer.C:
			actx, cancel := context.WithTimeout(ctx, 15*time.Minute)
			srv.RunDailyCleanupAndArchive(actx)
			cancel()
		}
	}
}
