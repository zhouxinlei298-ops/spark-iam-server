package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;

/**
 * 用户分页访问关系快照。
 *
 * <p>一次分页请求只读取一次用户访问关系，供组织数量统计和 RBAC 数据装配共享；
 * 构造后保持只读，避免下游增强器修改快照内容。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserPageRelationSnapshotLoader
 */
public class UserPageEnhanceContext {

    private static final UserPageEnhanceContext EMPTY =
            new UserPageEnhanceContext(Collections.emptyList(), Collections.emptyMap());

    private final List<UserRoleRelation> relations;
    private final Map<Long, List<UserRoleRelation>> relationsByUserId;

    /**
     * 构造只读的用户访问关系快照。
     *
     * @param relations 当前页全部用户关系
     * @param relationsByUserId 按用户 ID 分组后的关系
     */
    public UserPageEnhanceContext(List<UserRoleRelation> relations,
                                  Map<Long, List<UserRoleRelation>> relationsByUserId) {
        this.relations = Collections.unmodifiableList(relations);
        this.relationsByUserId = Collections.unmodifiableMap(relationsByUserId);
    }

    /**
     * 返回空快照，供空分页结果直接复用。
     *
     * @return 不包含任何用户关系的只读快照
     */
    public static UserPageEnhanceContext empty() {
        return EMPTY;
    }

    /**
     * 返回当前页全部用户关系。
     *
     * @return 只读用户关系列表
     */
    public List<UserRoleRelation> relations() {
        return relations;
    }

    /**
     * 返回指定用户的访问关系。
     *
     * @param userId 用户 ID
     * @return 该用户的关系列表；没有关系时返回空列表
     */
    public List<UserRoleRelation> getByUserId(Long userId) {
        return relationsByUserId.getOrDefault(userId, Collections.emptyList());
    }

    /**
     * 按用户和组织两级分组当前页关系。
     *
     * @return 用户 ID 到组织 ID 再到关系列表的分组结果
     */
    public Map<Long, Map<Long, List<UserRoleRelation>>> groupedByUserAndOrganization() {
        Map<Long, Map<Long, List<UserRoleRelation>>> grouped = new HashMap<>();
        for (UserRoleRelation relation : relations) {
            grouped.computeIfAbsent(relation.getUserId(), key -> new HashMap<>())
                    .computeIfAbsent(relation.getOrganizationId(), key -> new ArrayList<>())
                    .add(relation);
        }
        return grouped;
    }
}
