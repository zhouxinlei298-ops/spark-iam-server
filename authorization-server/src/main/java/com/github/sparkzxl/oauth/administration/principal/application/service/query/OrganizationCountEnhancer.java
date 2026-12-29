package com.github.sparkzxl.oauth.administration.principal.application.service.query;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserPageVO;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RelationTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.springframework.stereotype.Component;

/**
 * 用户分页组织数量统计器。
 *
 * <p>企业用户统计全局企业关系数量；RBAC0 用户沿用单组织计数；RBAC1/RBAC2 用户按关联组织去重计数。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserPageEnhanceContext
 */
@Component
public class OrganizationCountEnhancer {

    /**
     * 为当前页用户填充组织数量。
     *
     * @param records 当前页用户记录
     * @param context 当前页共享的用户关系快照
     */
    public void enhance(List<UserPageVO> records, UserPageEnhanceContext context) {
        if (records == null) {
            return;
        }
        for (UserPageVO user : records) {
            user.setOrganizationCount(calculate(user, context));
        }
    }

    private Long calculate(UserPageVO user, UserPageEnhanceContext context) {
        List<UserRoleRelation> relations = context.getByUserId(user.getId());
        // 企业用户按全局企业关系计数，不能把企业关系误算成组织关系。
        if (UserTypeEnum.ENTERPRISE.getCode().equals(user.getUserType())) {
            long enterpriseCount = relations.stream()
                    .filter(this::enterpriseRelation)
                    .count();
            if (enterpriseCount > 0) {
                return enterpriseCount;
            }
            // 企业用户经 RBAC0 直接挂组织归属（sys_users.organization_id）时同样计入，
            // 否则已保存的组织归属在列表上恒显示 0（2026-12-29 演练 O4）。
            return ObjectUtils.isNotEmpty(user.getOrganizationId()) ? 1L : 0L;
        }
        if (RBACModelEnum.RBAC0.getCode().equals(user.getRbacModel())
                && ObjectUtils.isNotEmpty(user.getOrganizationId())) {
            return 1L;
        }
        // RBAC1/RBAC2 同一用户可能关联多个组织，按 organizationId 去重后计数。
        Set<Long> organizationIds = relations.stream()
                .filter(relation -> !enterpriseRelation(relation))
                .map(UserRoleRelation::getOrganizationId)
                .filter(ObjectUtils::isNotEmpty)
                .collect(Collectors.toCollection(HashSet::new));
        organizationIds.remove(0L);
        return (long) organizationIds.size();
    }

    private boolean enterpriseRelation(UserRoleRelation relation) {
        return RelationTypeEnum.ENTERPRISE.getCode().equals(relation.getRelationType())
                && Long.valueOf(0L).equals(relation.getOrganizationId());
    }
}
