//go:build linux

package collector

import (
	"context"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"strings"
	"time"
)

// Docker Engine API access over the unix socket. Everything here is best
// effort: a missing socket, a permission error, a slow daemon or a malformed
// response simply yields no docker.* samples. No third-party client is used.
const (
	dockerSocketPath  = "/var/run/docker.sock"
	dockerAPIVersion  = "v1.41"
	dockerMaxStats    = 20
	dockerCallTimeout = 2 * time.Second
)

// dockerSamples returns container counters, or nil when Docker is unavailable.
func dockerSamples() (samples []Sample) {
	// Never let a collector panic take down the agent loop.
	defer func() {
		if r := recover(); r != nil {
			samples = nil
		}
	}()

	probe, err := net.DialTimeout("unix", dockerSocketPath, dockerCallTimeout)
	if err != nil {
		return nil // Docker not installed / not running: no docker.* metrics.
	}
	probe.Close()
	client := newDockerClient()

	var containers []dockerContainer
	if err := dockerGetJSON(client, "/containers/json?all=1", &containers); err != nil {
		return nil
	}

	running := 0
	for _, c := range containers {
		if c.State == "running" {
			running++
		}
	}
	total := len(containers)

	out := []Sample{
		{Key: "docker.container_total", Value: round2(float64(total))},
		{Key: "docker.container_running", Value: round2(float64(running))},
		{Key: "docker.container_stopped", Value: round2(float64(total - running))},
	}

	var cpuPct, memMB float64
	collected := 0
	for _, c := range containers {
		if c.State != "running" {
			continue
		}
		if collected >= dockerMaxStats {
			break // cap the number of stats calls so a cycle stays fast
		}
		collected++
		cpu, mem, ok := dockerContainerStats(client, c.ID)
		if !ok {
			continue
		}
		cpuPct += cpu
		memMB += mem
	}
	out = append(out,
		Sample{Key: "docker.cpu_usage_pct", Value: round2(cpuPct)},
		Sample{Key: "docker.mem_used_mb", Value: round2(memMB)},
	)
	return out
}

// newDockerClient builds an HTTP client whose dialer always targets the unix
// socket, so normal http.Request URLs can be used against the Docker API.
func newDockerClient() *http.Client {
	transport := &http.Transport{
		DialContext: func(ctx context.Context, _, _ string) (net.Conn, error) {
			dialer := net.Dialer{Timeout: dockerCallTimeout}
			return dialer.DialContext(ctx, "unix", dockerSocketPath)
		},
		DisableKeepAlives: true,
	}
	return &http.Client{Transport: transport, Timeout: dockerCallTimeout}
}

// dockerGetJSON performs one GET against the Docker API and decodes the body.
func dockerGetJSON(client *http.Client, path string, target any) error {
	url := fmt.Sprintf("http://docker/%s%s", dockerAPIVersion, path)
	resp, err := client.Get(url)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		io.Copy(io.Discard, resp.Body)
		return fmt.Errorf("docker api %s: status %d", path, resp.StatusCode)
	}
	return json.NewDecoder(resp.Body).Decode(target)
}

type dockerContainer struct {
	ID    string `json:"Id"`
	State string `json:"State"`
}

type dockerStats struct {
	CPUStats struct {
		CPUUsage struct {
			TotalUsage  float64   `json:"total_usage"`
			PercpuUsage []float64 `json:"percpu_usage"`
		} `json:"cpu_usage"`
		SystemCPUUsage float64 `json:"system_cpu_usage"`
		OnlineCPUs     float64 `json:"online_cpus"`
	} `json:"cpu_stats"`
	PreCPUStats struct {
		CPUUsage struct {
			TotalUsage float64 `json:"total_usage"`
		} `json:"cpu_usage"`
		SystemCPUUsage float64 `json:"system_cpu_usage"`
	} `json:"precpu_stats"`
	MemoryStats struct {
		Usage float64 `json:"usage"`
	} `json:"memory_stats"`
}

// dockerContainerStats returns one container's CPU percent and memory usage in
// MB. The CPU formula matches `docker stats`: cpuDelta/systemDelta*onlineCPUs*100.
func dockerContainerStats(client *http.Client, id string) (cpuPct float64, memMB float64, ok bool) {
	defer func() {
		if r := recover(); r != nil {
			cpuPct, memMB, ok = 0, 0, false
		}
	}()

	var stats dockerStats
	path := fmt.Sprintf("/containers/%s/stats?stream=false", strings.TrimSpace(id))
	if err := dockerGetJSON(client, path, &stats); err != nil {
		return 0, 0, false
	}

	onlineCPUs := stats.CPUStats.OnlineCPUs
	if onlineCPUs <= 0 {
		onlineCPUs = float64(len(stats.CPUStats.CPUUsage.PercpuUsage))
	}
	if onlineCPUs <= 0 {
		onlineCPUs = 1
	}
	cpuDelta := stats.CPUStats.CPUUsage.TotalUsage - stats.PreCPUStats.CPUUsage.TotalUsage
	systemDelta := stats.CPUStats.SystemCPUUsage - stats.PreCPUStats.SystemCPUUsage
	if cpuDelta > 0 && systemDelta > 0 {
		cpuPct = cpuDelta / systemDelta * onlineCPUs * 100
	}
	memMB = stats.MemoryStats.Usage / 1024 / 1024
	return cpuPct, memMB, true
}