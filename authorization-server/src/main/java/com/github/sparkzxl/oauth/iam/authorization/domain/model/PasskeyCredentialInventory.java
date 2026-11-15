package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * <p>
 * 用户 Passkey 凭据集合，用于表达跨凭据的领域规则。
 * </p>
 * <p>
 * 领域规则：主体仍持有 Passkey 之外的恢复路径（恢复码、TOTP、短信验证等）时，
 * 允许撤销最后一个生效中的 Passkey；没有任何其它恢复路径时不允许撤销，避免自锁账号。
 * 撤销未归属自己的凭据同样必须被拒绝。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public final class PasskeyCredentialInventory {

    private final List<PasskeyCredential> credentials;

    /**
     * 创建凭据集合。
     *
     * @param credentials 用户全部 Passkey 凭据
     */
    public PasskeyCredentialInventory(List<PasskeyCredential> credentials) {
        this.credentials = credentials == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(credentials));
    }

    /**
     * 统计生效中的凭据数量。
     *
     * @return 生效凭据数量
     */
    public long activeCount() {
        return credentials.stream().filter(PasskeyCredential::isActive).count();
    }

    /**
     * 判断给定凭据是否允许被撤销。
     *
     * @param credential                   目标凭据
     * @param hasAlternativeRecoveryMethod 主体是否仍持有 Passkey 之外的恢复路径
     * @return 目标生效，且不是「无任何其它恢复路径时的最后一个生效凭据」时返回 {@code true}
     */
    public boolean canRevoke(PasskeyCredential credential, boolean hasAlternativeRecoveryMethod) {
        return credential != null && credential.isActive()
                && (activeCount() > 1 || hasAlternativeRecoveryMethod);
    }

    /**
     * 获取全部凭据。
     *
     * @return 不可变凭据列表
     */
    public List<PasskeyCredential> credentials() {
        return credentials;
    }
}
