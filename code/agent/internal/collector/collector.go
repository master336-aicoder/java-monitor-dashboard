package collector

import (
	"net"
	"os"
	"runtime"
	"time"

	"github.com/gien/monitor-agent/internal/model"
)

// HostInfo returns hostname / primary IP / OS type for the register call.
func HostInfo() model.Host {
	hostname, err := os.Hostname()
	if err != nil || hostname == "" {
		hostname = "unknown"
	}
	return model.Host{
		Hostname: hostname,
		IP:       primaryIP(),
		OSType:   runtime.GOOS,
	}
}

// Collect samples the local machine and returns metric points.
// The objectId is the agent id: the platform maps agents to hosts by agent id.
func Collect(agentID string) []model.Point {
	now := time.Now().UnixMilli()
	var points []model.Point

	add := func(key string, value float64) {
		points = append(points, model.Point{
			ObjectType: "HOST",
			ObjectID:   agentID,
			MetricKey:  key,
			Timestamp:  now,
			Value:      value,
		})
	}

	samples := platformSamples()
	for _, s := range samples {
		add(s.Key, s.Value)
	}
	return points
}

// Sample is one metric reading produced by a platform specific collector.
type Sample struct {
	Key   string
	Value float64
}

func primaryIP() string {
	conn, err := net.Dial("udp", "8.8.8.8:80")
	if err != nil {
		addrs, ierr := net.InterfaceAddrs()
		if ierr != nil {
			return "127.0.0.1"
		}
		for _, addr := range addrs {
			if ipnet, ok := addr.(*net.IPNet); ok && !ipnet.IP.IsLoopback() && ipnet.IP.To4() != nil {
				return ipnet.IP.String()
			}
		}
		return "127.0.0.1"
	}
	defer conn.Close()
	return conn.LocalAddr().(*net.UDPAddr).IP.String()
}

// round2 keeps two decimals to avoid noisy payloads.
func round2(v float64) float64 {
	return float64(int64(v*100+0.5)) / 100
}