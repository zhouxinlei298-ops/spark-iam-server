package com.github.sparkzxl.integration.admin.api.platform.protection;

import com.github.sparkzxl.integration.admin.api.platform.protection.command.UserPlaintextDataCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.UserPlaintextDataResult;

/**
 * 协议无关的定向单用户明文数据揭示门面。
 *
 * <p>复用批量揭示的调用方准入、租户派生、用途校验、投影校验与揭示审计，只是把
 * 「用户资料 + 明文字段」收敛为一次调用；不提供绕过这些门面步骤的捷径。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
public interface UserPlaintextDataAdministrationOperations {

    /**
     * 执行定向单用户明文数据揭示。
     *
     * @param command 已完成调用方、租户、用途和字段校验的揭示命令
     * @return 用户轮廓与按字段揭示结果
     */
    UserPlaintextDataResult revealUserData(UserPlaintextDataCommand command);
}
