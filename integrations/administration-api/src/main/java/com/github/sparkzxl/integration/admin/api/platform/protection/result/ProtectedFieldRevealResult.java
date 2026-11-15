package com.github.sparkzxl.integration.admin.api.platform.protection.result;

import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;

/**
 * 批量明文揭示响应，不向调用方暴露数据保护技术元数据。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
@Data
@Builder
public class ProtectedFieldRevealResult implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<ProtectedFieldRevealItemResult> items;
}
