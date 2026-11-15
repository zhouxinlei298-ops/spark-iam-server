package com.github.sparkzxl.oauth.iam.authorization.application.port;

import java.util.List;

/**
 * <p>
 * 一次性恢复码生成器。
 * </p>
 * <p>
 * 只负责产生明文恢复码；调用方必须在返回浏览器前完成摘要落库，明文不得进入持久化、日志或审计正文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface RecoveryCodeGenerator {

    /**
     * 生成一批互不重复的明文恢复码。
     *
     * @return 明文恢复码列表
     */
    List<String> generate();
}
