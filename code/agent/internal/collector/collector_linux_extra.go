//go:build linux

package collector

import (
	"bufio"
	"os"
	"strconv"
	"strings"
)

// platformExtraSamples collects the "host deep metrics": TCP connection states,
// process count, file descriptor usage and disk I/O counters. Every helper is
// best effort: a missing file or a permission error simply drops its samples.
func platformExtraSamples() []Sample {
	out := make([]Sample, 0, 8)
	out = append(out, tcpStateSamples()...)
	out = append(out, processCountSamples()...)
	out = append(out, fdSamples()...)
	out = append(out, diskIoSamples()...)
	return out
}

// tcpStateSamples counts TCP connections per state from /proc/net/tcp and
// /proc/net/tcp6. The two files are disjoint (IPv4 vs IPv6 sockets), so the
// counts are summed; kernel state codes: 01=ESTABLISHED, 0A=LISTEN, 06=TIME_WAIT.
func tcpStateSamples() []Sample {
	established, listen, timeWait := 0.0, 0.0, 0.0
	found := false
	for _, path := range []string{"/proc/net/tcp", "/proc/net/tcp6"} {
		file, err := os.Open(path)
		if err != nil {
			continue
		}
		seen := false
		scanner := bufio.NewScanner(file)
		for scanner.Scan() {
			fields := strings.Fields(scanner.Text())
			// sl local_address rem_address st ... ; the header line has "st" too
			// but its state field is not a hex code, so parsing just fails.
			if len(fields) < 4 {
				continue
			}
			switch strings.ToUpper(fields[3]) {
			case "01":
				established++
				seen = true
			case "0A":
				listen++
				seen = true
			case "06":
				timeWait++
				seen = true
			}
		}
		file.Close()
		if seen {
			found = true
		}
	}
	if !found {
		return nil
	}
	return []Sample{
		{Key: "tcp.established", Value: round2(established)},
		{Key: "tcp.listen", Value: round2(listen)},
		{Key: "tcp.time_wait", Value: round2(timeWait)},
	}
}

// processCountSamples counts numeric entries under /proc (one per PID).
func processCountSamples() []Sample {
	entries, err := os.ReadDir("/proc")
	if err != nil {
		return nil
	}
	count := 0.0
	for _, entry := range entries {
		if !entry.IsDir() {
			continue
		}
		if isAllDigits(entry.Name()) {
			count++
		}
	}
	return []Sample{{Key: "process.count", Value: round2(count)}}
}

// fdSamples reports allocated file handles. /proc/sys/fs/file-nr holds three
// columns: allocated, free-but-unused, and the system maximum. We report the
// first column (allocated handles), which is the value usually graphed.
func fdSamples() []Sample {
	raw, err := os.ReadFile("/proc/sys/fs/file-nr")
	if err != nil {
		return nil
	}
	fields := strings.Fields(string(raw))
	if len(fields) == 0 {
		return nil
	}
	used, err := strconv.ParseFloat(fields[0], 64)
	if err != nil {
		return nil
	}
	return []Sample{{Key: "os.fd_used", Value: round2(used)}}
}

// diskIoSamples sums cumulative sectors read/written over physical block
// devices and converts them to KB (sectors * 512 / 1024). Like net.rx_bytes it
// is a monotonic counter, not a per-interval rate.
func diskIoSamples() []Sample {
	file, err := os.Open("/proc/diskstats")
	if err != nil {
		return nil
	}
	defer file.Close()

	var readKB, writeKB float64
	scanner := bufio.NewScanner(file)
	for scanner.Scan() {
		fields := strings.Fields(scanner.Text())
		// major minor name reads reads_merged sectors_read ... writes writes_merged sectors_written ...
		if len(fields) < 10 {
			continue
		}
		if !isPhysicalBlockDevice(fields[2]) {
			continue
		}
		readSectors, err := strconv.ParseFloat(fields[5], 64)
		if err != nil {
			continue
		}
		writeSectors, err := strconv.ParseFloat(fields[9], 64)
		if err != nil {
			continue
		}
		readKB += readSectors * 512 / 1024
		writeKB += writeSectors * 512 / 1024
	}
	return []Sample{
		{Key: "disk.io_read_kb", Value: round2(readKB)},
		{Key: "disk.io_write_kb", Value: round2(writeKB)},
	}
}

// isPhysicalBlockDevice keeps real disks (sd*, vd*, nvme*, hd*, xvd*) and skips
// virtual/pseudo devices (loop, ram, dm-, sr) plus partitions, so the counters
// are not double counted.
func isPhysicalBlockDevice(name string) bool {
	switch {
	case strings.HasPrefix(name, "loop"),
		strings.HasPrefix(name, "ram"),
		strings.HasPrefix(name, "dm-"),
		strings.HasPrefix(name, "sr"),
		strings.HasPrefix(name, "zram"):
		return false
	}
	switch {
	case strings.HasPrefix(name, "nvme"):
		// nvme0n1 is a disk, nvme0n1p1 is a partition.
		return !strings.Contains(name, "p")
	case strings.HasPrefix(name, "sd"),
		strings.HasPrefix(name, "vd"),
		strings.HasPrefix(name, "hd"),
		strings.HasPrefix(name, "xvd"):
		// sda is a disk, sda1 is a partition.
		return !endsWithDigit(name)
	}
	return false
}

func endsWithDigit(s string) bool {
	if s == "" {
		return false
	}
	return s[len(s)-1] >= '0' && s[len(s)-1] <= '9'
}

func isAllDigits(s string) bool {
	if s == "" {
		return false
	}
	for i := 0; i < len(s); i++ {
		if s[i] < '0' || s[i] > '9' {
			return false
		}
	}
	return true
}