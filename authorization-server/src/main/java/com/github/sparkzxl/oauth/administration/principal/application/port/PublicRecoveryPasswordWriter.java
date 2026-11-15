package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * 公开密码恢复的条件写入端口，不向应用层暴露持久化实体。
 * 必须加入调用方已有的可写事务，不负责流程编排、撤销或结果构造。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
public interface PublicRecoveryPasswordWriter {
    /**
     * 以可信主体、启动版本和持久化邮箱快照为条件更新编码密码。
     * 不匹配时不写入，调用方须中止整个改密及撤销待办事务。
     *
     * @param tenantId 已验证的租户标识
     * @param subjectId 同租户固定内部主体标识
     * @param expectedVersion 流程启动时固定的用户版本
     * @param expectedEmail 用户行持久化邮箱快照，不是明文投递地址
     * @param encodedPassword 已编码的新密码，禁止传入明文
     * @return 更新成功时返回同事务递增后的独立凭据世代；条件不匹配或世代耗尽时返回 null
     */
    Long update(String tenantId, Long subjectId, int expectedVersion, String expectedEmail, String encodedPassword);
}
