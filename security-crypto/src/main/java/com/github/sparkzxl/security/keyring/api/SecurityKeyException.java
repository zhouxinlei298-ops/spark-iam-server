package com.github.sparkzxl.security.keyring.api;

/**
 * 安全密钥异常。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class SecurityKeyException extends IllegalStateException {
    /**
     * 可公开的错误分类；异常不保留可能包含源值的 cause。文件来源的细分分类只描述
     * 路径、权限、属主等部署元数据，供运维定位挂载问题，语义上仍属来源不可用。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public enum Code {
        MISSING,
        INVALID_FORMAT,
        INVALID_LENGTH,
        DISABLED,
        SOURCE_UNAVAILABLE,
        DUPLICATE,
        INVALID_CONFIGURATION,
        CRYPTO_FAILURE,
        /** 登记的 file: 来源在文件系统上不存在；与 MISSING（登记项本身缺失）区分。 */
        SOURCE_ABSENT,
        /** 材料路径任一层级为符号链接，拒绝解析。 */
        SYMLINK_COMPONENT,
        /** 来源存在但不是普通文件。 */
        NOT_REGULAR_FILE,
        /** 材料文件字节数超出 1..128 的受控范围。 */
        SIZE_LIMIT,
        /** 材料属主与 user.home 属主不一致。 */
        OWNER_MISMATCH,
        /** user.home 不存在或属主不可解析，无法完成属主比对。 */
        HOME_OWNER_UNRESOLVABLE,
        /** 材料权限超出属主只读/读写范围。 */
        PERMISSION_TOO_OPEN,
        /** 读取前后属性比对发现材料被并发修改。 */
        UNSTABLE_SOURCE
    }

    private final Code code;
    private final String detail;

    /**
     * 创建不含材料、来源值或敏感 cause 的分类异常。
     *
     * @param code 不含敏感值的错误分类
     */
    public SecurityKeyException(Code code) {
        this(code, null);
    }

    /**
     * 创建带部署元数据细节的分类异常；细节只允许包含路径、权限、属主名称等
     * 定位信息，不得包含材料内容、来源值或 cause 链。
     *
     * @param code   不含敏感值的错误分类
     * @param detail 不含敏感值的定位细节，允许为 null
     */
    public SecurityKeyException(Code code, String detail) {
        super(
                detail == null
                        ? "Security keyring: " + code.name()
                        : "Security keyring: " + code.name() + " (" + detail + ")");
        this.code = code;
        this.detail = detail;
    }

    /**
     * 返回不含敏感值的定位细节。
     *
     * @return 部署元数据细节，未携带时为 null
     */
    public String detail() {
        return detail;
    }

    /**
     * 返回不含敏感值的错误分类。
     *
     * @return 不含敏感值的错误分类
     */
    public Code code() {
        return code;
    }
}
