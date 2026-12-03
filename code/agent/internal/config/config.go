package config

import (
	"crypto/rand"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"os"
	"path/filepath"
	"strings"
)

// Config is the on-disk agent configuration (agent.json next to the binary).
type Config struct {
	ServerURL          string `json:"serverUrl"`
	AgentID            string `json:"agentId"`
	Token              string `json:"token"`
	IntervalSeconds    int    `json:"intervalSeconds"`
	HeartbeatSeconds   int    `json:"heartbeatSeconds"`
	QueueCapacity      int    `json:"queueCapacity"`
	InsecureSkipVerify bool   `json:"insecureSkipVerify"`
	DiskMounts         []string `json:"diskMounts"`
	NetInterfaces      []string `json:"netInterfaces"`
}

// Load reads the config file, creating a template with a generated agent id
// and token when the file does not exist yet.
func Load(path string) (*Config, error) {
	data, err := os.ReadFile(path)
	if os.IsNotExist(err) {
		cfg := &Config{
			ServerURL:        "https://monitor.example.com/monitor",
			AgentID:          "agent-" + randomHex(6),
			Token:            randomHex(24),
			IntervalSeconds:  60,
			HeartbeatSeconds: 30,
			QueueCapacity:    5000,
		}
		if err := Save(path, cfg); err != nil {
			return nil, err
		}
		return cfg, nil
	}
	if err != nil {
		return nil, err
	}
	cfg := &Config{}
	if err := json.Unmarshal(data, cfg); err != nil {
		return nil, fmt.Errorf("parse %s: %w", path, err)
	}
	if cfg.AgentID == "" {
		cfg.AgentID = "agent-" + randomHex(6)
	}
	if cfg.Token == "" {
		cfg.Token = randomHex(24)
	}
	return cfg, nil
}

// Save writes the config with 0600 permissions.
func Save(path string, cfg *Config) error {
	if dir := filepath.Dir(path); dir != "" {
		_ = os.MkdirAll(dir, 0o755)
	}
	data, err := json.MarshalIndent(cfg, "", "  ")
	if err != nil {
		return err
	}
	return os.WriteFile(path, data, 0o600)
}

// Normalize applies defaults and trims trailing slashes from the server URL.
func (c *Config) Normalize() {
	c.ServerURL = strings.TrimRight(strings.TrimSpace(c.ServerURL), "/")
	if c.IntervalSeconds <= 0 {
		c.IntervalSeconds = 60
	}
	if c.HeartbeatSeconds <= 0 {
		c.HeartbeatSeconds = 30
	}
	if c.QueueCapacity <= 0 {
		c.QueueCapacity = 5000
	}
}

func randomHex(n int) string {
	buf := make([]byte, n)
	if _, err := rand.Read(buf); err != nil {
		return strings.Repeat("0", n*2)
	}
	return hex.EncodeToString(buf)
}