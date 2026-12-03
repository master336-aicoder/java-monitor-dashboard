package com.gien.monitor.domain.lifecycle;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gien.monitor.dao.entity.LifecycleEntry;
import com.gien.monitor.dao.entity.OsVersionInfo;
import com.gien.monitor.dao.mapper.LifecycleEntryMapper;
import com.gien.monitor.dao.mapper.OsVersionInfoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LifecycleService {

    private final LifecycleEntryMapper lifecycleEntryMapper;
    private final OsVersionInfoMapper osVersionInfoMapper;

    public List<LifecycleEntry> listEntries(String productType) {
        return lifecycleEntryMapper.selectList(new LambdaQueryWrapper<LifecycleEntry>()
                .eq(productType != null && !productType.isBlank(), LifecycleEntry::getProductType, productType)
                .orderByAsc(LifecycleEntry::getEolDate));
    }

    public LifecycleEntry saveEntry(LifecycleEntry entry) {
        if (entry.getId() == null) {
            lifecycleEntryMapper.insert(entry);
        } else {
            lifecycleEntryMapper.updateById(entry);
        }
        return entry;
    }

    public void deleteEntry(Long id) {
        lifecycleEntryMapper.deleteById(id);
    }

    public OsVersionInfo getOsVersion(Long hostId) {
        return osVersionInfoMapper.selectOne(new LambdaQueryWrapper<OsVersionInfo>()
                .eq(OsVersionInfo::getHostId, hostId).orderByDesc(OsVersionInfo::getCollectedAt).last("limit 1"));
    }

    public void saveOsVersion(OsVersionInfo info) {
        OsVersionInfo exists = getOsVersion(info.getHostId());
        if (exists != null) {
            info.setId(exists.getId());
            osVersionInfoMapper.updateById(info);
        } else {
            osVersionInfoMapper.insert(info);
        }
    }

    /**
     * Computes EOL status for every known OS version entry and returns aggregated risk buckets.
     */
    public Map<String, Object> eolSummary() {
        List<OsVersionInfo> infos = osVersionInfoMapper.selectList(null);
        List<LifecycleEntry> entries = listEntries("OS");
        Map<String, Long> buckets = new LinkedHashMap<>();
        buckets.put("EXPIRED", 0L);
        buckets.put("WITHIN_90D", 0L);
        buckets.put("WITHIN_180D", 0L);
        buckets.put("SUPPORTED", 0L);
        buckets.put("UNKNOWN", 0L);
        List<Map<String, Object>> rows = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (OsVersionInfo info : infos) {
            LifecycleEntry matched = match(entries, info);
            String bucket = "UNKNOWN";
            Long daysLeft = null;
            if (matched != null && matched.getEolDate() != null) {
                LocalDate eol = matched.getEolDate().toLocalDate();
                daysLeft = ChronoUnit.DAYS.between(today, eol);
                if (daysLeft < 0) {
                    bucket = "EXPIRED";
                } else if (daysLeft <= 90) {
                    bucket = "WITHIN_90D";
                } else if (daysLeft <= 180) {
                    bucket = "WITHIN_180D";
                } else {
                    bucket = "SUPPORTED";
                }
            }
            buckets.merge(bucket, 1L, Long::sum);
            Map<String, Object> row = new HashMap<>();
            row.put("hostId", info.getHostId());
            row.put("osName", info.getOsName());
            row.put("osVersion", info.getOsVersion());
            row.put("eolDate", matched == null ? null : matched.getEolDate());
            row.put("daysLeft", daysLeft);
            row.put("bucket", bucket);
            rows.add(row);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("buckets", buckets);
        result.put("items", rows);
        return result;
    }

    private LifecycleEntry match(List<LifecycleEntry> entries, OsVersionInfo info) {
        for (LifecycleEntry entry : entries) {
            if (entry.getProduct() == null || info.getOsName() == null) {
                continue;
            }
            if (info.getOsName().toLowerCase().contains(entry.getProduct().toLowerCase())
                    && entry.getVersion() != null
                    && info.getOsVersion() != null
                    && info.getOsVersion().startsWith(entry.getVersion())) {
                return entry;
            }
        }
        return null;
    }
}
