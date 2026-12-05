//go:build linux

package collector

import (
	"bufio"
	"os"
	"strconv"
	"strings"
	"syscall"
)

// platformSamples reads /proc and statfs; no external dependencies.
func platformSamples() []Sample {
	out := make([]Sample, 0, 32)
	out = append(out, cpuSamples()...)
	out = append(out, memorySamples()...)
	out = append(out, loadSamples()...)
	out = append(out, diskSamples("/")...)
	out = append(out, netSamples()...)
	out = append(out, uptimeSamples()...)
	out = append(out, platformExtraSamples()...)
	out = append(out, dockerSamples()...)
	return out
}

func cpuSamples() []Sample {
	file, err := os.Open("/proc/stat")
	if err != nil {
		return nil
	}
	defer file.Close()

	scanner := bufio.NewScanner(file)
	if !scanner.Scan() {
		return nil
	}
	fields := strings.Fields(scanner.Text())
	if len(fields) < 5 || fields[0] != "cpu" {
		return nil
	}
	var total, idle float64
	for i, raw := range fields[1:] {
		value, _ := strconv.ParseFloat(raw, 64)
		total += value
		if i == 3 || i == 4 { // idle + iowait
			idle += value
		}
	}
	cores := 0
	for scanner.Scan() {
		if strings.HasPrefix(scanner.Text(), "cpu") {
			cores++
		}
	}
	if total <= 0 {
		return nil
	}
	usage := (total - idle) / total * 100
	return []Sample{
		{Key: "cpu.usage", Value: round2(usage)},
		{Key: "cpu.cores", Value: float64(cores)},
	}
}

func memorySamples() []Sample {
	values := map[string]float64{}
	file, err := os.Open("/proc/meminfo")
	if err != nil {
		return nil
	}
	defer file.Close()
	scanner := bufio.NewScanner(file)
	for scanner.Scan() {
		fields := strings.Fields(scanner.Text())
		if len(fields) < 2 {
			continue
		}
		key := strings.TrimSuffix(fields[0], ":")
		value, err := strconv.ParseFloat(fields[1], 64)
		if err == nil {
			values[key] = value // kB
		}
	}
	total := values["MemTotal"] / 1024
	available := values["MemAvailable"] / 1024
	if available == 0 {
		available = (values["MemFree"] + values["Buffers"] + values["Cached"]) / 1024
	}
	used := total - available
	swapTotal := values["SwapTotal"] / 1024
	swapFree := values["SwapFree"] / 1024
	swapPct := 0.0
	if swapTotal > 0 {
		swapPct = (swapTotal - swapFree) / swapTotal * 100
	}
	pct := 0.0
	if total > 0 {
		pct = used / total * 100
	}
	return []Sample{
		{Key: "mem.total_mb", Value: round2(total)},
		{Key: "mem.used_mb", Value: round2(used)},
		{Key: "mem.available_mb", Value: round2(available)},
		{Key: "mem.usage_pct", Value: round2(pct)},
		{Key: "swap.usage_pct", Value: round2(swapPct)},
	}
}

func loadSamples() []Sample {
	raw, err := os.ReadFile("/proc/loadavg")
	if err != nil {
		return nil
	}
	fields := strings.Fields(string(raw))
	if len(fields) < 3 {
		return nil
	}
	parse := func(s string) float64 {
		v, _ := strconv.ParseFloat(s, 64)
		return round2(v)
	}
	return []Sample{
		{Key: "cpu.load1", Value: parse(fields[0])},
		{Key: "cpu.load5", Value: parse(fields[1])},
		{Key: "cpu.load15", Value: parse(fields[2])},
	}
}

func diskSamples(mount string) []Sample {
	var stat syscall.Statfs_t
	if err := syscall.Statfs(mount, &stat); err != nil {
		return nil
	}
	bsize := float64(stat.Bsize)
	total := float64(stat.Blocks) * bsize
	free := float64(stat.Bavail) * bsize
	used := total - free
	pct := 0.0
	if total > 0 {
		pct = used / total * 100
	}
	inodePct := 0.0
	if stat.Files > 0 {
		inodePct = float64(stat.Files-stat.Ffree) / float64(stat.Files) * 100
	}
	const gb = 1024 * 1024 * 1024
	return []Sample{
		{Key: "disk.usage_pct", Value: round2(pct)},
		{Key: "disk.used_gb", Value: round2(used / gb)},
		{Key: "disk.total_gb", Value: round2(total / gb)},
		{Key: "disk.inode_usage_pct", Value: round2(inodePct)},
	}
}

func netSamples() []Sample {
	file, err := os.Open("/proc/net/dev")
	if err != nil {
		return nil
	}
	defer file.Close()
	var rx, tx float64
	scanner := bufio.NewScanner(file)
	for scanner.Scan() {
		line := scanner.Text()
		idx := strings.Index(line, ":")
		if idx < 0 {
			continue
		}
		name := strings.TrimSpace(line[:idx])
		if name == "lo" || strings.HasPrefix(name, "docker") || strings.HasPrefix(name, "veth") {
			continue
		}
		fields := strings.Fields(line[idx+1:])
		if len(fields) < 9 {
			continue
		}
		r, _ := strconv.ParseFloat(fields[0], 64)
		t, _ := strconv.ParseFloat(fields[8], 64)
		rx += r
		tx += t
	}
	return []Sample{
		{Key: "net.rx_bytes", Value: rx},
		{Key: "net.tx_bytes", Value: tx},
	}
}

func uptimeSamples() []Sample {
	raw, err := os.ReadFile("/proc/uptime")
	if err != nil {
		return nil
	}
	fields := strings.Fields(string(raw))
	if len(fields) == 0 {
		return nil
	}
	value, _ := strconv.ParseFloat(fields[0], 64)
	return []Sample{{Key: "os.uptime_sec", Value: value}}
}