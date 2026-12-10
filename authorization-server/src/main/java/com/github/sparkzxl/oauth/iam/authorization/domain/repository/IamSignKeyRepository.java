package com.github.sparkzxl.oauth.iam.authorization.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;

/**
 * <p>
 * IAM 签名密钥仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-08-15 17:11:38
 */
public interface IamSignKeyRepository extends IService<IamSignKey> {

    /**
     * 查询指定发行方的全部签名密钥元数据。
     *
     * <p>按创建时间升序返回；返回结果仅包含数据库元数据，不读取私钥文件内容。</p>
     *
     * @param issuer IAM 发行方标识
     * @return 指定发行方的签名密钥元数据列表
     */
    List<IamSignKey> listByIssuer(String issuer);

    /**
     * 查询签名密钥管理列表，最多500条；协议密钥查询保持完整。
     * @param issuer 签发者
     * @return 受限的管理展示列表
     */
    List<IamSignKey> listForManagementByIssuer(String issuer);

    /**
     * 查询指定发行方的变更令牌（行数 + 最近更新时间），用于多节点运行期收敛的廉价短路。
     *
     * <p>SQL 仅使用 COUNT/MAX 聚合（MySQL/PostgreSQL 通用），不读取密钥材料；
     * 令牌不变时收敛器整轮跳过，避免周期性读取私钥文件。</p>
     *
     * @param issuer IAM 发行方标识
     * @return 含 {@code cnt} 与 {@code latest} 的聚合结果；无数据时 cnt=0
     */
    Map<String, Object> selectChangeToken(String issuer);

    /**
     * 查询指定发行方和算法当前的唯一 ACTIVE 签名密钥。
     *
     * <p>查询条件同时校验 {@code state=ACTIVE} 与 {@code active_key_marker=ACTIVE}，
     * 与唯一约束共同收敛并发激活期间的 Active Key 视图。</p>
     *
     * @param issuer    IAM 发行方标识
     * @param algorithm JWS 算法
     * @return 当前 ACTIVE Key；不存在时返回 {@code null}
     */
    IamSignKey findActive(String issuer, String algorithm);

    /**
     * 条件退役指定发行方和算法的当前 ACTIVE 签名密钥。
     *
     * <p>更新排除指定目标 Key，只允许把原 ACTIVE Key 更新为 RETIRED；
     * 返回更新行数用于识别并发状态变化。</p>
     *
     * @param issuer     IAM 发行方标识
     * @param algorithm  JWS 算法
     * @param excludedId 即将激活的目标 Key ID
     * @param changedAt  状态变更时间
     * @return 条件更新行数；0 表示没有匹配的旧 ACTIVE Key 或已被并发修改
     */
    int retireCurrentActive(String issuer,
                            String algorithm,
                            Long excludedId,
                            LocalDateTime changedAt);

    /**
     * 按期望状态和乐观锁版本执行条件状态迁移。
     *
     * <p>只有当前状态与版本完全匹配时才写入目标状态、递增版本并维护
     * {@code active_key_marker} 及对应生命周期时间；返回更新行数用于识别并发冲突。</p>
     *
     * @param id              签名密钥 ID
     * @param expectedState   期望的当前状态
     * @param expectedVersion 期望的当前乐观锁版本
     * @param nextState       目标状态
     * @param changedAt       状态变更时间
     * @return 条件更新行数；0 表示状态或版本已并发变化
     */
    int transition(Long id,
                   IamSignKeyState expectedState,
                   Integer expectedVersion,
                   IamSignKeyState nextState,
                   LocalDateTime changedAt);

}