package org.apollo.oauth.administration.organization.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import lombok.*;
import lombok.experimental.Accessors;

/**
 * 工作台VO对象
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-03-17 09:03:36
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Accessors(chain = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = false)
@ApiModel(value = "WorkspaceVO", description = "工作台VO对象")
public class WorkspaceVO implements Serializable {

    private static final long serialVersionUID = -5938030004316898158L;
    @ApiModelProperty(value = "用户数量")
    private Long userCount;

    @ApiModelProperty(value = "角色数量")
    private Long roleCount;

    @ApiModelProperty(value = "菜单数量")
    private Long menuCount;

    @ApiModelProperty(value = "组织数量")
    private Long organizationCount;

    @ApiModelProperty(value = "认证接入统计")
    private AuthAccessStatsVO authAccessStats;

    @ApiModelProperty(value = "安全态势统计")
    private SecurityStatsVO securityStats;

    @ApiModelProperty(value = "组织人事统计")
    private OrganizationStatsVO organizationStats;

    @ApiModelProperty(value = "企业认证统计")
    private EnterpriseStatsVO enterpriseStats;

    @ApiModelProperty(value = "工单统计")
    private WorkOrderStatsVO workOrderStats;

    @ApiModelProperty(value = "系统配置统计")
    private SystemStatsVO systemStats;

    /**
     * 认证访问统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "AuthAccessStatsVO", description = "认证接入统计VO对象")
    public static class AuthAccessStatsVO implements Serializable {

        private static final long serialVersionUID = 6143766034124819960L;

        @ApiModelProperty(value = "应用数量")
        private Long applicationCount;

        @ApiModelProperty(value = "应用客户端数量")
        private Long applicationClientCount;

        @ApiModelProperty(value = "授权范围数量")
        private Long applicationScopeCount;

        @ApiModelProperty(value = "应用资源数量")
        private Long applicationResourceCount;

        @ApiModelProperty(value = "身份源数量")
        private Long socialIdentitySourceCount;

        @ApiModelProperty(value = "社会化用户数量")
        private Long socialUserCount;
    }

    /**
     * 安全统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "SecurityStatsVO", description = "安全态势统计VO对象")
    public static class SecurityStatsVO implements Serializable {

        private static final long serialVersionUID = 5038567330473565849L;

        @ApiModelProperty(value = "今日登录次数")
        private Long todayLoginCount;

        @ApiModelProperty(value = "月度登录次数")
        private Long monthLoginCount;

        @ApiModelProperty(value = "月度成功登录次数")
        private Long monthSuccessLoginCount;

        @ApiModelProperty(value = "月度失败登录次数")
        private Long monthFailedLoginCount;

        @ApiModelProperty(value = "月度登录成功率")
        private BigDecimal monthLoginSuccessRate;


        @ApiModelProperty(value = "密码拦截数量")
        private Long passwordBlockCount;

        @ApiModelProperty(value = "月度登录趋势")
        private List<LoginTrendVO> monthLoginTrend;
    }

    /**
     * 登录Trend展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "LoginTrendVO", description = "登录趋势VO对象")
    public static class LoginTrendVO implements Serializable {

        private static final long serialVersionUID = 7870823783927184174L;

        @ApiModelProperty(value = "日期")
        private String date;

        @ApiModelProperty(value = "总次数")
        private Long totalCount;

        @ApiModelProperty(value = "成功次数")
        private Long successCount;

        @ApiModelProperty(value = "失败次数")
        private Long failedCount;
    }

    /**
     * 组织统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "OrganizationStatsVO", description = "组织人事统计VO对象")
    public static class OrganizationStatsVO implements Serializable {

        private static final long serialVersionUID = 555988623907997613L;

        @ApiModelProperty(value = "用户数量")
        private Long userCount;

        @ApiModelProperty(value = "组织数量")
        private Long organizationCount;

        @ApiModelProperty(value = "角色数量")
        private Long roleCount;

        @ApiModelProperty(value = "职位数量")
        private Long positionCount;

        @ApiModelProperty(value = "岗位数量")
        private Long stationCount;

        @ApiModelProperty(value = "用户组数量")
        private Long userGroupCount;

        @ApiModelProperty(value = "组织类别数量")
        private Long organizationGroupCount;

        @ApiModelProperty(value = "岗位组数量")
        private Long stationGroupCount;
    }

    /**
     * 企业统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "EnterpriseStatsVO", description = "企业认证统计VO对象")
    public static class EnterpriseStatsVO implements Serializable {

        private static final long serialVersionUID = -5377218359849675442L;

        @ApiModelProperty(value = "企业数量")
        private Long enterpriseCount;

        @ApiModelProperty(value = "企业认证数量")
        private Long enterpriseAuthCount;

        @ApiModelProperty(value = "企业认证通过数量")
        private Long enterpriseAuthPassedCount;

        @ApiModelProperty(value = "企业认证待处理数量")
        private Long enterpriseAuthPendingCount;

        @ApiModelProperty(value = "企业认证失败数量")
        private Long enterpriseAuthFailedCount;

        @ApiModelProperty(value = "企业主体数量")
        private Long enterpriseSubjectCount;

        @ApiModelProperty(value = "企业资质数量")
        private Long enterpriseQualificationCount;

        @ApiModelProperty(value = "企业CA数量")
        private Long enterpriseCaCount;
    }

    /**
     * 工单排序统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "WorkOrderStatsVO", description = "工单统计VO对象")
    public static class WorkOrderStatsVO implements Serializable {

        private static final long serialVersionUID = 5256458477564135944L;

        @ApiModelProperty(value = "工单数量")
        private Long workOrderCount;

        @ApiModelProperty(value = "待执行工单数量")
        private Long pendingWorkOrderCount;

        @ApiModelProperty(value = "执行成功工单数量")
        private Long successWorkOrderCount;

        @ApiModelProperty(value = "执行失败工单数量")
        private Long failedWorkOrderCount;

        @ApiModelProperty(value = "工单模板数量")
        private Long workOrderTemplateCount;

        @ApiModelProperty(value = "工单模板字段数量")
        private Long workOrderTemplateFieldCount;
    }

    /**
     * System统计展示对象。
     *
     * @author zhouxinlei
     * @since 2026-07-20
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Accessors(chain = true)
    @ApiModel(value = "SystemStatsVO", description = "系统配置统计VO对象")
    public static class SystemStatsVO implements Serializable {

        private static final long serialVersionUID = -4568780847501246158L;

        @ApiModelProperty(value = "菜单数量")
        private Long menuCount;

        @ApiModelProperty(value = "资源数量")
        private Long resourceCount;

        @ApiModelProperty(value = "字典分类数量")
        private Long dictCategoryCount;

        @ApiModelProperty(value = "参数数量")
        private Long parameterCount;

        @ApiModelProperty(value = "数据源数量")
        private Long datasourceCount;
    }
}
