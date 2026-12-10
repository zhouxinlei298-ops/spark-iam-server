package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.MenuMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleAuthorityMapper;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 角色权限保存必须只作用于「当前菜单类型」内可授权的 ID：空类型拒绝、越界整单拒绝、
 * 勾选类型内未授权的新菜单必须放行、空范围不删不插（与 P0-1 应用菜单端点同源语义，2026-12-08 补齐）。
 *
 * @author zhouxinlei
 * @since 2026-12-08
 */
class RoleAuthorityRepositoryImplTest {

    private static final long ROLE_ID = 100L;
    private static final String MENU_TYPE = "PC";

    // PC：菜单 11（按钮 21）、未授权新菜单 12；H5：菜单 31
    private static final long PC_MENU_ID = 11L;
    private static final long PC_BUTTON_ID = 21L;
    private static final long NEW_MENU_ID = 12L;
    private static final long OTHER_MENU_ID = 31L;
    private static final long REMOVED_MENU_ID = 99L;

    private final RoleAuthorityMapper roleAuthorityMapper = mock(RoleAuthorityMapper.class);

    private final MenuMapper menuMapper = mock(MenuMapper.class);

    private final ResourceRepository resourceRepository = mock(ResourceRepository.class);

    private RoleAuthorityRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, RoleAuthority.class);
        TableInfoHelper.initTableInfo(assistant, Menu.class);
        TableInfoHelper.initTableInfo(assistant, Resource.class);
        repository = spy(new RoleAuthorityRepositoryImpl());
        ReflectionTestUtils.setField(repository, "baseMapper", roleAuthorityMapper);
        ReflectionTestUtils.setField(repository, "menuMapper", menuMapper);
        ReflectionTestUtils.setField(repository, "resourceRepository", resourceRepository);
        // 批量写入（saveBatch）在运行时依赖 SqlSession，单元测试用 stub 承接，改为对写入集合做断言。
        doReturn(true).when(repository).saveBatch(anyCollection());
        // spy 的 stubbing 自身会被记为一次调用，清除后再由用例断言真实写入次数。
        clearInvocations(repository);
    }

    private void mockPcGrantableScopeWithExistingAuthority() {
        // 授权表：PC 菜单 11 已授权（另混入 H5 菜单 31 验证读范围按类型收敛）
        RoleAuthority pcMenu = authorityRow(AuthorityTypeEnum.MENU, PC_MENU_ID);
        RoleAuthority otherMenu = authorityRow(AuthorityTypeEnum.MENU, OTHER_MENU_ID);
        when(roleAuthorityMapper.selectList(any())).thenReturn(Lists.newArrayList(pcMenu, otherMenu));
        // 类型全量菜单：11 + 12（12 为未授权新菜单）
        Menu granted = new Menu();
        granted.setId(PC_MENU_ID);
        Menu newMenu = new Menu();
        newMenu.setId(NEW_MENU_ID);
        when(menuMapper.selectList(any())).thenReturn(Lists.newArrayList(granted, newMenu));
        // 类型内资源：按钮 21
        Resource pcButton = new Resource();
        pcButton.setId(PC_BUTTON_ID);
        pcButton.setType(ResourceTypeEnum.BUTTON.getCode());
        when(resourceRepository.list(any())).thenReturn(Lists.newArrayList(pcButton));
    }

    private static RoleAuthority authorityRow(AuthorityTypeEnum authorityType, Long authorityId) {
        RoleAuthority row = new RoleAuthority();
        row.setRoleId(ROLE_ID);
        row.setAuthorityType(authorityType.name());
        row.setAuthorityId(authorityId);
        return row;
    }

    @Test
    void saveRejectsBlankMenuType() {
        assertThatThrownBy(() -> repository.saveRoleAuthorityBatch(ROLE_ID, " ", null, null))
                .isInstanceOf(Exception.class)
                .hasMessageContaining("菜单类型不能为空");
        verify(roleAuthorityMapper, never()).delete(any());
    }

    @Test
    void saveRejectsOutOfRangeIds() {
        mockPcGrantableScopeWithExistingAuthority();

        // 越界：已删除菜单 99 与其他类型菜单 31 混入提交
        assertThatThrownBy(() -> repository.saveRoleAuthorityBatch(ROLE_ID, MENU_TYPE,
                Sets.newHashSet(PC_BUTTON_ID), Sets.newHashSet(PC_MENU_ID, REMOVED_MENU_ID, OTHER_MENU_ID)))
                .isInstanceOf(Exception.class)
                .hasMessageContaining("授权项已变更");
        verify(roleAuthorityMapper, never()).delete(any());
        verify(repository, never()).saveBatch(anyCollection());
    }

    @Test
    void saveAcceptsNewlyGrantedMenuWithinTypeScope() {
        // 回归：勾选「当前未授权、但类型内合法」的新菜单 12 必须放行
        mockPcGrantableScopeWithExistingAuthority();

        assertThat(repository.saveRoleAuthorityBatch(ROLE_ID, MENU_TYPE,
                Sets.newHashSet(PC_BUTTON_ID), Sets.newHashSet(PC_MENU_ID, NEW_MENU_ID))).isTrue();

        verify(roleAuthorityMapper).delete(any());
        // 批量写入：一次 saveBatch 承载菜单 11/12 与按钮 21 共 3 行
        ArgumentCaptor<Collection<RoleAuthority>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(repository).saveBatch(captor.capture());
        assertThat(captor.getValue()).hasSize(3);
        assertThat(captor.getValue()).extracting(RoleAuthority::getAuthorityId)
                .containsExactlyInAnyOrder(PC_MENU_ID, NEW_MENU_ID, PC_BUTTON_ID);
    }

    @Test
    void saveKeepsOtherMenuTypeWhenCurrentTypeHasNoScope() {
        // 当前类型无任何可授权范围：空提交直接通过，不删不插
        when(roleAuthorityMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(menuMapper.selectList(any())).thenReturn(Collections.emptyList());

        assertThat(repository.saveRoleAuthorityBatch(ROLE_ID, MENU_TYPE, null, null)).isTrue();

        verify(roleAuthorityMapper, never()).delete(any());
        verify(repository, never()).saveBatch(anyCollection());
    }
}
