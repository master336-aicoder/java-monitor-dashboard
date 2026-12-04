//go:build windows

package collector

import (
	"encoding/json"
	"os/exec"
	"strings"
)

// platformSamples shells out to PowerShell CIM queries. This keeps the agent a
// single static binary with no cgo and no third-party dependencies.
const psScript = `
$ErrorActionPreference = 'SilentlyContinue'
$cpu = Get-CimInstance Win32_Processor | Measure-Object -Property LoadPercentage -Average
$os  = Get-CimInstance Win32_OperatingSystem
$disks = Get-CimInstance Win32_LogicalDisk -Filter "DriveType=3"
$net = Get-NetAdapterStatistics | Measure-Object -Property ReceivedBytes,SentBytes -Sum
$result = [ordered]@{
  cpuPct      = [double]$cpu.Average
  cores       = [double](($cpuCores = Get-CimInstance Win32_Processor | Measure-Object -Property NumberOfLogicalProcessors -Sum).Sum)
  memTotalKb  = [double]$os.TotalVisibleMemorySize
  memFreeKb   = [double]$os.FreePhysicalMemory
  diskTotalB  = [double](($disks | Measure-Object -Property Size -Sum).Sum)
  diskFreeB   = [double](($disks | Measure-Object -Property FreeSpace -Sum).Sum)
  rxBytes     = [double]$net.Sum[0]
  txBytes     = [double]$net.Sum[1]
  uptimeSec   = [double]((Get-Date) - $os.LastBootUpTime).TotalSeconds
}
$result | ConvertTo-Json -Compress
`

type winStats struct {
	CPUPct     float64 `json:"cpuPct"`
	Cores      float64 `json:"cores"`
	MemTotalKb float64 `json:"memTotalKb"`
	MemFreeKb  float64 `json:"memFreeKb"`
	DiskTotalB float64 `json:"diskTotalB"`
	DiskFreeB  float64 `json:"diskFreeB"`
	RxBytes    float64 `json:"rxBytes"`
	TxBytes    float64 `json:"txBytes"`
	UptimeSec  float64 `json:"uptimeSec"`
}

func platformSamples() []Sample {
	out, err := exec.Command("powershell", "-NoProfile", "-NonInteractive", "-Command", psScript).Output()
	if err != nil {
		return nil
	}
	var stats winStats
	if err := json.Unmarshal([]byte(strings.TrimSpace(string(out))), &stats); err != nil {
		return nil
	}

	const gb = 1024 * 1024 * 1024
	memTotalMb := stats.MemTotalKb / 1024
	memFreeMb := stats.MemFreeKb / 1024
	memUsedMb := memTotalMb - memFreeMb
	memPct := 0.0
	if memTotalMb > 0 {
		memPct = memUsedMb / memTotalMb * 100
	}
	diskTotalGb := stats.DiskTotalB / gb
	diskFreeGb := stats.DiskFreeB / gb
	diskPct := 0.0
	if diskTotalGb > 0 {
		diskPct = (diskTotalGb - diskFreeGb) / diskTotalGb * 100
	}

	return []Sample{
		{Key: "cpu.usage", Value: round2(stats.CPUPct)},
		{Key: "cpu.cores", Value: stats.Cores},
		{Key: "mem.total_mb", Value: round2(memTotalMb)},
		{Key: "mem.used_mb", Value: round2(memUsedMb)},
		{Key: "mem.available_mb", Value: round2(memFreeMb)},
		{Key: "mem.usage_pct", Value: round2(memPct)},
		{Key: "swap.usage_pct", Value: 0},
		{Key: "disk.usage_pct", Value: round2(diskPct)},
		{Key: "disk.used_gb", Value: round2(diskTotalGb - diskFreeGb)},
		{Key: "disk.total_gb", Value: round2(diskTotalGb)},
		{Key: "disk.inode_usage_pct", Value: 0},
		{Key: "net.rx_bytes", Value: stats.RxBytes},
		{Key: "net.tx_bytes", Value: stats.TxBytes},
		{Key: "os.uptime_sec", Value: stats.UptimeSec},
	}
}