package com.github.sparkzxl.integration.admin.api.platform.protection;

import com.github.sparkzxl.integration.admin.api.platform.protection.command.ProtectedFieldRevealCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult;

/**
 * 协议无关的受信任受保护字段批量明文揭示门面。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface ProtectedFieldRevealAdministrationOperations {

    /**
     * 执行显式批量明文揭示。
     *
     * @param command 已完成调用方、租户、用途和字段校验的揭示命令
     * @return 按主体和字段返回的揭示结果
     */
    ProtectedFieldRevealResult reveal(ProtectedFieldRevealCommand command);
}
