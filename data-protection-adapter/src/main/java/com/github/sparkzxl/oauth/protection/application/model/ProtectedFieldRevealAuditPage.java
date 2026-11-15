package com.github.sparkzxl.oauth.protection.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 揭示审计分页结果。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public final class ProtectedFieldRevealAuditPage {

    private final List<ProtectedFieldRevealAuditRecordView> records;
    private final long total;
    private final long current;
    private final long size;

    public ProtectedFieldRevealAuditPage(List<ProtectedFieldRevealAuditRecordView> records, long total,
                                         long current, long size) {
        this.records = Collections.unmodifiableList(new ArrayList<>(records));
        this.total = total;
        this.current = current;
        this.size = size;
    }

    public List<ProtectedFieldRevealAuditRecordView> getRecords() {
        return records;
    }

    public long getTotal() {
        return total;
    }

    public long getCurrent() {
        return current;
    }

    public long getSize() {
        return size;
    }
}
