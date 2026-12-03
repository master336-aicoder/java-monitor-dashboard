package com.gien.monitor.domain.support;

import lombok.Data;

@Data
public class PageQuery {

    private long page = 1;
    private long size = 20;
    private String keyword;
    private String sortBy;
    private String sortOrder = "desc";

    public long safePage() {
        return page < 1 ? 1 : page;
    }

    public long safeSize() {
        if (size < 1) {
            return 20;
        }
        return Math.min(size, 200);
    }
}
