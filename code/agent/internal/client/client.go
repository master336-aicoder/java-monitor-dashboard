package client

import (
	"bytes"
	"crypto/tls"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"time"

	"github.com/gien/monitor-agent/internal/model"
)

// Client pushes data to the monitor platform over HTTPS.
type Client struct {
	baseURL  string
	agentID  string
	token    string
	http     *http.Client
}

func New(serverURL, agentID, token string, insecureSkipVerify bool) *Client {
	transport := &http.Transport{
		TLSClientConfig:     &tls.Config{InsecureSkipVerify: insecureSkipVerify},
		MaxIdleConnsPerHost: 4,
		IdleConnTimeout:     90 * time.Second,
	}
	return &Client{
		baseURL: serverURL,
		agentID: agentID,
		token:   token,
		http:    &http.Client{Timeout: 30 * time.Second, Transport: transport},
	}
}

func (c *Client) Register(host model.Host, version string) error {
	body := map[string]any{
		"agentId":  c.agentID,
		"hostname": host.Hostname,
		"ip":       host.IP,
		"version":  version,
		"osType":   host.OSType,
		"token":    c.token,
	}
	return c.post("/agent/v1/register", body, nil)
}

func (c *Client) Heartbeat(queueSize int, dropped int64) error {
	body := map[string]any{
		"agentId":      c.agentID,
		"token":        c.token,
		"queueSize":    queueSize,
		"droppedCount": dropped,
	}
	return c.post("/agent/v1/heartbeat", body, nil)
}

// Ingest pushes a batch and returns how many points the server accepted.
func (c *Client) Ingest(points []model.Point) (int, error) {
	if len(points) == 0 {
		return 0, nil
	}
	body := map[string]any{
		"agentId": c.agentID,
		"token":   c.token,
		"points":  points,
	}
	var result struct {
		Accepted int `json:"accepted"`
	}
	if err := c.post("/agent/v1/ingest", body, &result); err != nil {
		return 0, err
	}
	return result.Accepted, nil
}

func (c *Client) post(path string, body any, out any) error {
	payload, err := json.Marshal(body)
	if err != nil {
		return err
	}
	req, err := http.NewRequest(http.MethodPost, c.baseURL+path, bytes.NewReader(payload))
	if err != nil {
		return err
	}
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("X-Agent-Id", c.agentID)
	req.Header.Set("X-Agent-Token", c.token)

	resp, err := c.http.Do(req)
	if err != nil {
		return err
	}
	defer resp.Body.Close()

	raw, err := io.ReadAll(io.LimitReader(resp.Body, 1<<20))
	if err != nil {
		return err
	}
	if resp.StatusCode >= 300 {
		return fmt.Errorf("%s -> HTTP %d: %s", path, resp.StatusCode, truncate(string(raw), 200))
	}
	var env model.Envelope
	if err := json.Unmarshal(raw, &env); err != nil {
		return fmt.Errorf("%s -> invalid response: %w", path, err)
	}
	if env.Code != "0" {
		return fmt.Errorf("%s -> code=%s message=%s", path, env.Code, env.Message)
	}
	if out != nil && len(env.Data) > 0 {
		if err := json.Unmarshal(env.Data, out); err != nil {
			return fmt.Errorf("%s -> decode data: %w", path, err)
		}
	}
	return nil
}

func truncate(s string, n int) string {
	if len(s) <= n {
		return s
	}
	return s[:n] + "..."
}