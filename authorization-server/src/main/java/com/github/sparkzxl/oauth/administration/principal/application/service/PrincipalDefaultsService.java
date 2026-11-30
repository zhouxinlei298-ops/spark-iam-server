package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Station;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 主体默认数据确保服务。
 *
 * <p>保证当前租户始终存在一套可用的默认主体数据：默认组织类别、默认组织、默认角色、默认岗位
 * （及支撑显示的默认岗位组）。解决「租户未初始化组织/岗位/角色时，用户 RBAC 配置下拉为空、
 * 无法完成授权」的问题；默认行是真实落库数据，用户保存引用它们即为有效引用。</p>
 *
 * <p>幂等策略：按 {@link #DEFAULT_CODE} 编码查缺补插，已存在则跳过；因此空租户、已完成
 * 引导的租户、历史租户都能获得同一套默认选项。租户归属由租户插件按当前上下文自动填充。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PrincipalDefaultsService {

    /** 默认主体数据的统一编码 */
    public static final String DEFAULT_CODE = "default";

    private final OrganizationGroupRepository organizationGroupRepository;
    private final OrganizationRepository organizationRepository;
    private final RoleGroupRepository roleGroupRepository;
    private final RoleRepository roleRepository;
    private final StationRepository stationRepository;
    private final StationGroupRepository stationGroupRepository;
    private final CurrentTenantProvider currentTenantProvider;

    /** 每租户仅确保一次的进程内收敛标记，避免管理端高频 list 并发触发重复插入 */
    private final Set<String> ensuredTenants = ConcurrentHashMap.newKeySet();

    /**
     * 确保当前租户存在全部默认主体数据（幂等）。
     *
     * <p>在管理端数据源 list 查询与租户初始化引导时调用；单个默认行插入失败不阻断其余默认行，
     * 由调用方决定是否容忍（数据源场景下缺一项仅表现为该项无默认选项）。</p>
     */
    public void ensureDefaults() {
        String tenantId = currentTenantProvider.currentTenantId();
        if (tenantId != null && !ensuredTenants.add(tenantId)) {
            return;
        }
        ensureOrganizationGroup();
        ensureOrganization();
        ensureRoleGroup();
        ensureRole();
        ensureStation();
    }

    private void ensureOrganizationGroup() {
        try {
            boolean exists = organizationGroupRepository.count(
                    Wrappers.<OrganizationGroup>lambdaQuery().eq(OrganizationGroup::getCode, DEFAULT_CODE)) > 0;
            if (exists) {
                return;
            }
            organizationGroupRepository.save(new OrganizationGroup()
                    .setCode(DEFAULT_CODE)
                    .setName("默认类别")
                    .setType("0")
                    .setSort(0)
                    .setStatus(true)
                    .setDescribe("系统默认组织类别，用于未指定类别时的组织归属"));
        } catch (Exception e) {
            log.warn("确保默认组织类别失败，继续处理其余默认数据", e);
        }
    }

    private void ensureOrganization() {
        try {
            boolean exists = organizationRepository.count(
                    Wrappers.<Organization>lambdaQuery().eq(Organization::getLabel, "默认组织")) > 0;
            if (exists) {
                return;
            }
            organizationRepository.save(new Organization()
                    .setLabel("默认组织")
                    .setOrganizationType(DEFAULT_CODE)
                    .setSort(0)
                    .setStatus(true)
                    .setDescribe("系统默认组织，用于未指定组织时的用户归属"));
        } catch (Exception e) {
            log.warn("确保默认组织失败，继续处理其余默认数据", e);
        }
    }


    private void ensureRoleGroup() {
        try {
            boolean exists = roleGroupRepository.count(
                    Wrappers.<RoleGroup>lambdaQuery().eq(RoleGroup::getCode, DEFAULT_CODE)) > 0;
            if (exists) {
                return;
            }
            roleGroupRepository.save(new RoleGroup()
                    .setCode(DEFAULT_CODE)
                    .setName("默认类别")
                    .setSort(0)
                    .setStatus(true));
        } catch (Exception e) {
            log.warn("确保默认角色类别失败，继续处理其余默认数据", e);
        }
    }

    private void ensureRole() {
        try {
            boolean exists = roleRepository.count(
                    Wrappers.<Role>lambdaQuery().eq(Role::getCode, DEFAULT_CODE)) > 0;
            if (exists) {
                return;
            }
            Role role = new Role()
                    .setType(DEFAULT_CODE)
                    .setCode(DEFAULT_CODE)
                    .setName("默认角色")
                    .setDescribe("系统默认角色，用于未指定角色时的用户授权")
                    .setStatus(true)
                    .setEditStatus(false);
            roleRepository.save(role);
        } catch (Exception e) {
            log.warn("确保默认角色失败，继续处理其余默认数据", e);
        }
    }

    private void ensureStation() {
        try {
            boolean exists = stationGroupRepository.count(
                    Wrappers.<StationGroup>lambdaQuery().eq(StationGroup::getCode, DEFAULT_CODE)) > 0;
            if (!exists) {
                stationGroupRepository.save(new StationGroup()
                        .setCode(DEFAULT_CODE)
                        .setName("默认岗位类别")
                        .setSort(0)
                        .setStatus(true));
            }
            boolean stationExists = stationRepository.count(
                    Wrappers.<Station>lambdaQuery().eq(Station::getCode, DEFAULT_CODE)) > 0;
            if (stationExists) {
                return;
            }
            stationRepository.save(new Station()
                    .setType(DEFAULT_CODE)
                    .setCode(DEFAULT_CODE)
                    .setName("默认岗位")
                    .setStatus(true)
                    .setDescribe("系统默认岗位，用于未指定岗位时的用户授权"));
        } catch (Exception e) {
            log.warn("确保默认岗位失败，继续处理其余默认数据", e);
        }
    }
}
