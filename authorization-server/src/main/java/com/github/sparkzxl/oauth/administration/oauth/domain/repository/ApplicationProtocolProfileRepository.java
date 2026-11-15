package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;

/**
 * <p>
 * 应用 profile 仓储端口；资源目录和绑定是唯一事实来源
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public interface ApplicationProtocolProfileRepository extends ApplicationProtocolProfileQuery {
    /**
     * 为新应用登记默认 profile，必须加入应用创建事务。
     * @param appId 已保存应用标识
     * @param tenantId 已保存应用租户
     * @param actor 已保存应用创建人
     * @throws IllegalStateException 插入失败时抛出
     */
    void createDefault(String appId, String tenantId, Long actor);
    /**
     * 同事务删除应用 profile 与资源绑定，不删除共享资源目录。
     * @param appId 已删除应用的可信标识
     * @param tenantId 已删除应用所属租户
     * @throws IllegalArgumentException 应用或租户为空时抛出
     */
    void removeForApplication(String appId, String tenantId);

    /**
     * 登记或更新资源目录行（按资源 URI 唯一）。
     *
     * <p>写入前必须通过与管理面/运行期同一套校验：URI 规范化、范围合法、版本 CAS。
     * 新建时 {@code expectedVersion} 必须为空；更新时必须与当前版本一致，否则按冲突拒绝。</p>
     *
     * @param registration 资源登记命令
     * @return 规范化后的资源 URI
     * @throws IllegalArgumentException 入参非法或版本冲突时抛出
     */
    String saveResource(com.github.sparkzxl.oauth.administration.shared.contract.application.ApiResourceRegistration registration);

    /**
     * 启用或停用资源目录行。
     *
     * @param resourceIndicator 资源 URI
     * @param enabled           目标状态
     * @param expectedVersion   期望版本；为空表示不做版本校验
     * @throws IllegalArgumentException 资源不存在或版本冲突时抛出
     */
    void updateResourceStatus(String resourceIndicator, boolean enabled, Long expectedVersion);

    /**
     * 登记或更新应用资源绑定。
     *
     * <p>绑定必须命中同租户可见且已启用的资源目录行，否则拒绝——运行期读取是失败关闭的，
     * 写入端不允许产生"写了但运行期看不到"的行。</p>
     *
     * @param registration 绑定登记命令
     * @throws IllegalArgumentException 应用未登记、资源不可用或版本冲突时抛出
     */
    void saveBinding(
            com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationResourceBindingRegistration registration);

    /**
     * 删除应用资源绑定（不删除共享资源目录行）。
     *
     * @param appId             应用标识
     * @param resourceIndicator 资源 URI
     * @throws IllegalArgumentException 入参非法时抛出
     */
    void removeBinding(String appId, String resourceIndicator);

    /**
     * 读取资源目录行的范围（TENANT / PLATFORM），用于写入策略判定。
     *
     * @param resourceIndicator 资源 URI
     * @return 资源范围；未登记时为空
     */
    java.util.Optional<String> resourceScopeOf(String resourceIndicator);

    /**
     * 统计仍在使用该资源的启用绑定数量（跨租户，只返回数量）。
     *
     * <p>停用资源前的预检：只要还有应用绑定它，停用就会让那些应用立刻失败关闭，因此必须先解除绑定。</p>
     *
     * @param resourceIndicator 资源 URI
     * @return 启用状态的绑定数量
     */
    long countEnabledBindings(String resourceIndicator);
    /** 保存当前租户应用内省登记；版本冲突失败关闭。 */
    void saveIntrospectionScope(String appId, String tenantId, boolean trusted,
            boolean exposable, long expectedVersion, Long actor);
}

