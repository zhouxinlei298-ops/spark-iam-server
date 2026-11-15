package com.github.sparkzxl.oauth.administration.oauth.domain.model;

import java.util.Collections;
import java.util.List;
import lombok.Getter;

/**
 * 分页结果。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Getter
public final class PageResult<T> {

    private final long current;
    private final long size;
    private final long total;
    private final List<T> records;

    /**
     * PageResult构造器。
     *
     * @param current 当前页
     * @param size    每页数量
     * @param total   total参数
     * @param records 记录参数
     */
    public PageResult(long current, long size, long total, List<T> records) {
        this.current = current;
        this.size = size;
        this.total = total;
        this.records = records == null ? Collections.emptyList() : records;
    }
}
