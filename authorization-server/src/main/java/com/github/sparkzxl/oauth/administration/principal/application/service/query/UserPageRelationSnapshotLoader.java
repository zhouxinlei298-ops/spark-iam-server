package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import org.springframework.stereotype.Component;

/**
 * 用户分页访问关系快照加载器。
 *
 * <p>每个分页请求只查询一次用户关系，避免组织数量统计和 RBAC 装配重复访问数据库。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserPageEnhanceContext
 */
@Component
@RequiredArgsConstructor
public class UserPageRelationSnapshotLoader {

    private final UserRoleRelationRepository userRoleRelationRepository;

    /**
     * 加载当前页用户的访问关系快照。
     *
     * @param records 当前页用户记录
     * @return 用户关系快照；空页返回空快照且不访问数据库
     */
    public UserPageEnhanceContext load(List<UserPageVO> records) {
        if (CollectionUtils.isEmpty(records)) {
            return UserPageEnhanceContext.empty();
        }
        List<Long> userIdList = records.stream()
                .map(UserPageVO::getId)
                .distinct()
                .collect(Collectors.toList());
        List<UserRoleRelation> relations = userRoleRelationRepository.listByUserIds(userIdList);
        Map<Long, List<UserRoleRelation>> grouped = relations.stream()
                .collect(Collectors.groupingBy(UserRoleRelation::getUserId));
        return new UserPageEnhanceContext(relations, grouped);
    }
}
