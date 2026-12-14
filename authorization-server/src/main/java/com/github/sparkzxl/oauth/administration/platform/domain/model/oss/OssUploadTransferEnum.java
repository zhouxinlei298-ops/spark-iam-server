package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

/**
 * 上传传输方式，固定自动判定、服务端中转与浏览器直传编码。
 *
 * <p>与 {@link OssUploadModeEnum}（分片方式）正交：分片方式由文件大小决定，
 * 传输方式由存储配置决定，任何传输方式下分片方式均独立判定。
 * relay 表示浏览器 PUT 服务端接片接口、服务端流式转发内网 OSS；
 * direct 表示浏览器直传供应商预签名 URL，仅对公网 Endpoint 有效。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
@Getter
public enum OssUploadTransferEnum {

    /**
     * 按 Endpoint 内网特征自动判定（默认值）。
     */
    AUTO("auto", "自动判定"),
    /**
     * 服务端中转：每片 PUT 服务端接片接口。
     */
    RELAY("relay", "服务端中转"),
    /**
     * 浏览器直传：供应商预签名 URL（仅公网 Endpoint 有效）。
     */
    DIRECT("direct", "浏览器直传");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssUploadTransferEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 稳定编码，作为 HTTP 契约序列化输出，保证取值不受枚举名影响。
     *
     * @return 稳定编码（auto/relay/direct）
     */
    @JsonValue
    public String getCode() {
        return code;
    }

    /**
     * 解析稳定编码，空值归一为自动判定，未知编码拒绝使用。
     * 同时作为 HTTP 契约反序列化入口，非法编码在请求进入前即被拒绝。
     *
     * @param code 持久化或快照编码；空白视为 AUTO
     * @return 对应契约枚举
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static OssUploadTransferEnum fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return AUTO;
        }
        String normalized = code.trim();
        for (OssUploadTransferEnum value : values()) {
            if (value.code.equals(normalized)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的上传传输方式编码：" + normalized);
    }
}
