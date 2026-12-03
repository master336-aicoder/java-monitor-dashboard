package main

import (
	"flag"
	"log"
	"os"
	"os/signal"
	"path/filepath"
	"syscall"
	"time"

	"github.com/gien/monitor-agent/internal/buffer"
	"github.com/gien/monitor-agent/internal/client"
	"github.com/gien/monitor-agent/internal/collector"
	"github.com/gien/monitor-agent/internal/config"
)

// Version is injected at build time via -ldflags "-X main.Version=..."
var Version = "1.0.0"

const batchSize = 500

func main() {
	log.SetFlags(log.LstdFlags)

	cfgPath := flag.String("config", defaultConfigPath(), "path to agent config file")
	once := flag.Bool("once", false, "collect and push one batch then exit")
	flag.Parse()

	cfg, err := config.Load(*cfgPath)
	if err != nil {
		log.Fatalf("load config: %v", err)
	}
	cfg.Normalize()

	log.Printf("monitor-agent %s starting, server=%s agentId=%s interval=%ds",
		Version, cfg.ServerURL, cfg.AgentID, cfg.IntervalSeconds)

	api := client.New(cfg.ServerURL, cfg.AgentID, cfg.Token, cfg.InsecureSkipVerify)
	queue := buffer.New(cfg.QueueCapacity)

	if err := api.Register(collector.HostInfo(), Version); err != nil {
		log.Printf("register failed (will retry on next heartbeat): %v", err)
	}

	if *once {
		points := collector.Collect(cfg.AgentID)
		accepted, err := api.Ingest(points)
		if err != nil {
			log.Fatalf("ingest failed: %v", err)
		}
		log.Printf("pushed %d points, accepted %d", len(points), accepted)
		return
	}

	stop := make(chan struct{})
	go func() {
		sig := make(chan os.Signal, 1)
		signal.Notify(sig, syscall.SIGINT, syscall.SIGTERM)
		<-sig
		log.Printf("shutdown signal received")
		close(stop)
	}()

	collectTicker := time.NewTicker(time.Duration(cfg.IntervalSeconds) * time.Second)
	heartbeatTicker := time.NewTicker(time.Duration(cfg.HeartbeatSeconds) * time.Second)
	defer collectTicker.Stop()
	defer heartbeatTicker.Stop()

	collectOnce(api, queue, cfg)

	for {
		select {
		case <-stop:
			flush(api, queue)
			return
		case <-collectTicker.C:
			collectOnce(api, queue, cfg)
		case <-heartbeatTicker.C:
			if err := api.Heartbeat(queue.Len(), queue.Dropped()); err != nil {
				log.Printf("heartbeat failed: %v", err)
			}
		}
	}
}

func collectOnce(api *client.Client, queue *buffer.Ring, cfg *config.Config) {
	points := collector.Collect(cfg.AgentID)
	if len(points) == 0 {
		return
	}
	queue.Push(points)
	flush(api, queue)
}

// flush drains the ring buffer until empty or a push failure occurs.
func flush(api *client.Client, queue *buffer.Ring) {
	for {
		batch := queue.Peek(batchSize)
		if len(batch) == 0 {
			return
		}
		accepted, err := api.Ingest(batch)
		if err != nil {
			log.Printf("ingest failed, keeping %d points buffered: %v", queue.Len(), err)
			return
		}
		queue.Drop(accepted)
		log.Printf("pushed %d points (accepted %d, buffered %d)", len(batch), accepted, queue.Len())
		if accepted < len(batch) {
			return
		}
	}
}

func defaultConfigPath() string {
	exe, err := os.Executable()
	if err != nil {
		return "agent.json"
	}
	return filepath.Join(filepath.Dir(exe), "agent.json")
}