package com.github.sparkzxl.oauth.administration.principal.application.model;

/**
 * 已领取流程的数据库操作绑定；只携带慢速比较材料，不携带密码、验证码或浏览器票据。
 * 盐和比较值必须在进入 PROCESSING 时固定，重试不得自行重新生成。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public final class PublicAccountOperationCommand {
    private final String tenant;
    private final String purpose;
    private final String flowId;
    private final String verifierVersion;
    private final byte[] salt;
    private final byte[] verifier;
    private final long hardExpiresAt;

    /**
     * 创建已绑定的操作请求；数组防御复制，不生成含比较材料的 toString。
     *
     * @param tenant          已验证的租户标识
     * @param purpose         固定入口用途
     * @param flowId          固定流程 UUID
     * @param verifierVersion 固定请求比较算法版本
     * @param salt            进入 PROCESSING 时固定的 32 字节随机盐
     * @param verifier        固定完整请求计算得到的 32 字节比较值
     * @param hardExpiresAt   流程固定截止时间，UTC Unix 毫秒
     */
    public PublicAccountOperationCommand(String tenant, String purpose, String flowId, String verifierVersion,
                                         byte[] salt, byte[] verifier, long hardExpiresAt) {
        if (tenant == null || !tenant.matches("[A-Za-z0-9_-]{1,64}")
                || !("registration".equals(purpose) || "password-reset".equals(purpose))
                || flowId == null || !flowId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
                || verifierVersion == null || verifierVersion.length() > 32
                || salt == null || salt.length != 32 || verifier == null || verifier.length != 32
                || hardExpiresAt <= 0) {
            throw new IllegalArgumentException("invalid public account operation binding");
        }
        this.tenant = tenant;
        this.purpose = purpose;
        this.flowId = flowId;
        this.verifierVersion = verifierVersion;
        this.salt = salt.clone();
        this.verifier = verifier.clone();
        this.hardExpiresAt = hardExpiresAt;
    }

    /**
     * 返回可信租户标识。
     *
     * @return 可信租户标识
     */
    public String getTenant() {
        return tenant;
    }
    /**
     * 返回固定入口用途。
     *
     * @return 固定入口用途
     */
    public String getPurpose() {
        return purpose;
    }
    /**
     * 返回服务端流程标识。
     *
     * @return 服务端固定流程 UUID
     */
    public String getFlowId() {
        return flowId;
    }
    /**
     * 返回请求比较算法版本。
     *
     * @return 请求比较算法版本
     */
    public String getVerifierVersion() {
        return verifierVersion;
    }
    /**
     * 返回随机盐的防御副本。
     *
     * @return 固定随机盐的防御副本
     */
    public byte[] getSalt() {
        return salt.clone();
    }
    /**
     * 返回请求比较值的防御副本。
     *
     * @return 固定请求比较值的防御副本
     */
    public byte[] getVerifier() {
        return verifier.clone();
    }
    /**
     * 返回固定截止时间 UTC 毫秒。
     *
     * @return 流程固定截止时间，UTC Unix 毫秒
     */
    public long getHardExpiresAt() {
        return hardExpiresAt;
    }
}
