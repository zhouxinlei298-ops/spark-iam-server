package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.io.Serializable;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 应用层审计分页数据；与已发布 SDK 分页模型隔离。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> records;
    private long total;
    private long current;
    private long size;

    /**
     * 创建应用层审计分页数据；与已发布 SDK 分页模型隔离。
     *
     * @param records 记录列表
     * @param total   总记录数
     * @param current 当前页
     * @param size    每页数量
     * @return 分页结果
     */
    public static <T> PageResult<T> of(List<T> records, long total, long current, long size) {
        return PageResult.<T>builder()
                .records(records)
                .total(total)
                .current(current)
                .size(size)
                .build();
    }
}
