package com.github.sparkzxl.oauth.iam.authorization.application.port;

import java.util.Map;

/**
 * <p>
 * WebAuthn options JSON 读取端口。
 * </p>
 * <p>
 * SparkIAM ceremony 以 JSON 文本返回 options，HTTP 契约需要结构化对象；JSON 库、解析策略与错误
 * 归一化属于 infrastructure 细节，应用层只消费解析结果。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface WebAuthnOptionsReader {

    /**
     * 解析 WebAuthn options JSON。
     *
     * @param optionsJson SparkIAM 返回的 options JSON
     * @return 结构化 options
     * @throws IllegalStateException JSON 非法或不是对象时抛出
     */
    Map<String, Object> read(String optionsJson);
}
