package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.util.List;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyRuntimeRefreshVO;

/**
 * <p>
 * IAM 签名密钥生命周期服务。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public interface IamSignKeyService {

    /**
     * 发布签名密钥。
     *
     * <p>先校验单个私有 JWK 并原子写入受限目录，再保存 PUBLISHED 元数据；
     * 元数据或审计 Outbox 失败时文件保留为孤立受限文件。</p>
     *
     * @param command       发布命令
     * @param actorRef      opaque 操作主体引用
     * @param correlationId 请求关联 ID
     * @return 不含私钥内容的签名密钥元数据
     */
    IamSignKeyLifecycleVO publish(IamSignKeyPublishCommand command, String actorRef, String correlationId);

    /**
     * 激活签名密钥。
     *
     * <p>支持 PUBLISHED 或带 ROLLBACK_ 原因码的 RETIRED Key；
     * 同一事务内条件退役旧 ACTIVE Key，再条件激活目标 Key。</p>
     *
     * @param id            签名密钥 ID
     * @param command       状态变更命令
     * @param actorRef      opaque 操作主体引用
     * @param correlationId 请求关联 ID
     * @return 不含私钥内容的签名密钥元数据
     */
    IamSignKeyLifecycleVO activate(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId);

    /**
     * 退役签名密钥。
     *
     * <p>ACTIVE Key 必须通过激活替换 Key 的流程退役，避免当前发行方没有可用签名 Key；
     * 本方法仅保留显式生命周期入口并校验状态版本。</p>
     *
     * @param id            签名密钥 ID
     * @param command       状态变更命令
     * @param actorRef      opaque 操作主体引用
     * @param correlationId 请求关联 ID
     * @return 不含私钥内容的签名密钥元数据
     */
    IamSignKeyLifecycleVO retire(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId);

    /**
     * 撤销签名密钥。
     *
     * <p>仅允许撤销 PUBLISHED 或 RETIRED Key；REVOKED 是不可恢复终态。</p>
     *
     * @param id            签名密钥 ID
     * @param command       状态变更命令
     * @param actorRef      opaque 操作主体引用
     * @param correlationId 请求关联 ID
     * @return 不含私钥内容的签名密钥元数据
     */
    IamSignKeyLifecycleVO revoke(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId);

    /**
     * 查询当前发行方的签名密钥元数据列表。
     *
     * @return 不含私钥、文件路径和摘要的元数据列表
     */
    List<IamSignKeyLifecycleVO> list();

    /**
     * 手动刷新本节点运行期签名密钥快照（0006 第 5.3 节）。
     *
     * <p>无状态变更、不写审计；{@code managed=false}（provider 缺席）或刷新失败时返回
     * {@code refreshed=false} 而非抛出异常。刷新实现先完整校验再原子替换，失败保留旧快照。</p>
     *
     * @return 收敛结果（refreshed/activeKid/keyCount/lastRefreshError），不含密钥材料
     */
    IamSignKeyRuntimeRefreshVO runtimeRefresh();
}