package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuResourceSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import com.google.common.collect.Lists;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用菜单资源的回显与保存都必须只作用于「当前菜单类型」内仍存在的授权，范围只从菜单快照派生。
 *
 * <p>不变量：菜单快照自带按钮 / 接口归属，按菜单 ID 调 {@code findResourcesByIds} 查不到资源；
 * 该误用曾让回显把按钮 / 接口全部过滤成未勾选。测试数据因此使用带按钮 / 接口的菜单快照。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-07
 */
class ApplicationResourceRepositoryImplTest {

    private static final String APP_ID = "AP20261016101";
    private static final String MENU_TYPE = "PC";
    private static final String OTHER_MENU_TYPE = "H5";

    // PC：菜单 11（按钮 21、接口 22）、菜单 12（按钮 23）；H5：菜单 31（按钮 41）
    private static final long PC_MENU_ID = 11L;
    private static final long PC_BUTTON_ID = 21L;
    private static final long PC_API_ID = 22L;
    private static final long PC_CHILD_MENU_ID = 12L;
    private static final long PC_CHILD_BUTTON_ID = 23L;
    private static final long OTHER_MENU_ID = 31L;
    private static final long OTHER_BUTTON_ID = 41L;
    // 已删除菜单 / 孤儿资源：仍在授权表里，但不在任何菜单快照内
    private static final long REMOVED_MENU_ID = 99L;
    private static final long ORPHAN_RESOURCE_ID = 51L;

    private final ApplicationResourceMapper applicationResourceMapper = mock(ApplicationResourceMapper.class);

    private final MenuResourceSnapshotPort menuResourceSnapshotPort = mock(MenuResourceSnapshotPort.class);

    private ApplicationResourceRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), ApplicationResource.class);
        repository = new ApplicationResourceRepositoryImpl(menuResourceSnapshotPort);
        ReflectionTestUtils.setField(repository, "baseMapper", applicationResourceMapper);
    }

    @Test
    void saveReplacesOnlyAuthoritiesInCurrentMenuType() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE))
                .thenReturn(Lists.newArrayList(pcMenu(), pcChildMenu()));

        assertThat(repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE,
                ids(PC_BUTTON_ID, PC_API_ID, PC_CHILD_BUTTON_ID),
                ids(PC_MENU_ID, PC_CHILD_MENU_ID))).isTrue();

        // 删除范围按类型配对，且不包含其他菜单类型
        ArgumentCaptor<LambdaQueryWrapper<ApplicationResource>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(applicationResourceMapper).delete(wrapperCaptor.capture());
        LambdaQueryWrapper<ApplicationResource> wrapper = wrapperCaptor.getValue();
        assertThat(wrapper.getSqlSegment())
                .contains("app_id")
                .contains("authority_type")
                .contains("authority_id")
                .contains("OR");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(APP_ID, AuthorityTypeEnum.MENU.name(), AuthorityTypeEnum.RESOURCE.name(),
                        PC_MENU_ID, PC_CHILD_MENU_ID, PC_BUTTON_ID, PC_API_ID, PC_CHILD_BUTTON_ID)
                .doesNotContain(OTHER_MENU_ID, OTHER_BUTTON_ID);

        // 只写入当前类型范围内的授权，菜单与资源分别落对应类型
        ArgumentCaptor<ApplicationResource> insertCaptor = ArgumentCaptor.forClass(ApplicationResource.class);
        verify(applicationResourceMapper, times(5)).insert(insertCaptor.capture());
        assertThat(insertCaptor.getAllValues()).allSatisfy(row -> assertThat(row.getAppId()).isEqualTo(APP_ID));
        assertThat(insertCaptor.getAllValues())
                .filteredOn(row -> AuthorityTypeEnum.MENU.name().equals(row.getAuthorityType()))
                .extracting(ApplicationResource::getAuthorityId)
                .containsExactlyInAnyOrder(PC_MENU_ID, PC_CHILD_MENU_ID);
        assertThat(insertCaptor.getAllValues())
                .filteredOn(row -> AuthorityTypeEnum.RESOURCE.name().equals(row.getAuthorityType()))
                .extracting(ApplicationResource::getAuthorityId)
                .containsExactlyInAnyOrder(PC_BUTTON_ID, PC_API_ID, PC_CHILD_BUTTON_ID);
        // 范围只取一次菜单快照，且绝不以菜单 ID 反查资源
        verify(menuResourceSnapshotPort, times(1)).findMenus(MENU_TYPE);
        verify(menuResourceSnapshotPort, never()).findResourcesByIds(anyList());
    }

    @Test
    void saveDeletesOnlyMenuAuthoritiesWhenCurrentMenuTypeHasNoResources() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE))
                .thenReturn(Lists.newArrayList(MenuSnapshot.builder().id(PC_MENU_ID).build()));

        assertThat(repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE, null, ids(PC_MENU_ID))).isTrue();

        ArgumentCaptor<LambdaQueryWrapper<ApplicationResource>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(applicationResourceMapper).delete(wrapperCaptor.capture());
        LambdaQueryWrapper<ApplicationResource> wrapper = wrapperCaptor.getValue();
        assertThat(wrapper.getSqlSegment()).contains("authority_type").doesNotContain("OR");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(APP_ID, AuthorityTypeEnum.MENU.name(), PC_MENU_ID)
                .doesNotContain(AuthorityTypeEnum.RESOURCE.name());
        verify(applicationResourceMapper, times(1)).insert(any(ApplicationResource.class));
    }

    @Test
    void saveWithEmptySelectionClearsAuthoritiesInCurrentMenuType() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        assertThat(repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE, null, null)).isTrue();

        verify(applicationResourceMapper).delete(any());
        verify(applicationResourceMapper, never()).insert(any(ApplicationResource.class));
    }

    @Test
    void saveRejectsResourceIdsOutsideCurrentMenuType() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        assertThatThrownBy(() -> repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE,
                ids(PC_BUTTON_ID, OTHER_BUTTON_ID), ids(PC_MENU_ID)))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("授权项已变更，请刷新后重试");

        // 整单拒绝：越界时既不删除也不插入
        verify(applicationResourceMapper, never()).delete(any());
        verify(applicationResourceMapper, never()).insert(any(ApplicationResource.class));
    }

    @Test
    void saveRejectsMenuIdsOutsideCurrentMenuType() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        assertThatThrownBy(() -> repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE,
                ids(PC_BUTTON_ID), ids(PC_MENU_ID, OTHER_MENU_ID)))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("授权项已变更，请刷新后重试");

        verify(applicationResourceMapper, never()).delete(any());
        verify(applicationResourceMapper, never()).insert(any(ApplicationResource.class));
    }

    @Test
    void saveDoesNothingWhenCurrentMenuTypeHasNoMenus() {
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Collections.emptyList());

        assertThat(repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE, null, null)).isTrue();

        verify(applicationResourceMapper, never()).delete(any());
        verify(applicationResourceMapper, never()).insert(any(ApplicationResource.class));
        verify(menuResourceSnapshotPort, times(1)).findMenus(MENU_TYPE);
        verify(menuResourceSnapshotPort, never()).findResourcesByIds(anyList());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "  ")
    void saveRejectsBlankMenuType(String menuType) {
        assertThatThrownBy(() -> repository.saveApplicationResourceBatch(
                APP_ID, menuType, ids(PC_BUTTON_ID), ids(PC_MENU_ID)))
                .isInstanceOf(ArgumentException.class)
                .hasMessage("菜单类型不能为空");

        verify(menuResourceSnapshotPort, never()).findMenus(any());
        verify(applicationResourceMapper, never()).delete(any());
        verify(applicationResourceMapper, never()).insert(any(ApplicationResource.class));
    }

    @Test
    void getApplicationResourceOnlyReturnsAuthoritiesOfTheRequestedMenuType() {
        when(applicationResourceMapper.selectList(any())).thenReturn(Lists.newArrayList(
                authority(AuthorityTypeEnum.MENU, PC_MENU_ID),
                authority(AuthorityTypeEnum.MENU, PC_CHILD_MENU_ID),
                authority(AuthorityTypeEnum.MENU, OTHER_MENU_ID),
                authority(AuthorityTypeEnum.MENU, REMOVED_MENU_ID),
                authority(AuthorityTypeEnum.RESOURCE, PC_BUTTON_ID),
                authority(AuthorityTypeEnum.RESOURCE, PC_API_ID),
                authority(AuthorityTypeEnum.RESOURCE, PC_CHILD_BUTTON_ID),
                authority(AuthorityTypeEnum.RESOURCE, OTHER_BUTTON_ID),
                authority(AuthorityTypeEnum.RESOURCE, ORPHAN_RESOURCE_ID)));
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE))
                .thenReturn(Lists.newArrayList(pcMenu(), pcChildMenu()));

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getAppId()).isEqualTo(APP_ID);
        assertThat(result.getMenuIdList()).containsExactly(PC_MENU_ID, PC_CHILD_MENU_ID);
        assertThat(result.getButtonIdList()).containsExactly(PC_BUTTON_ID, PC_CHILD_BUTTON_ID);
        assertThat(result.getApiIdList()).containsExactly(PC_API_ID);
        // 范围只取一次菜单快照，且绝不以菜单 ID 反查资源
        verify(menuResourceSnapshotPort, times(1)).findMenus(MENU_TYPE);
        verify(menuResourceSnapshotPort, never()).findResourcesByIds(anyList());
    }

    @ParameterizedTest
    @NullAndEmptySource
    void getApplicationResourceWithoutMenuTypeReturnsEveryMenuType(String menuType) {
        when(applicationResourceMapper.selectList(any())).thenReturn(Lists.newArrayList(
                authority(AuthorityTypeEnum.MENU, PC_MENU_ID),
                authority(AuthorityTypeEnum.MENU, OTHER_MENU_ID),
                authority(AuthorityTypeEnum.MENU, REMOVED_MENU_ID),
                authority(AuthorityTypeEnum.RESOURCE, PC_BUTTON_ID),
                authority(AuthorityTypeEnum.RESOURCE, PC_API_ID),
                authority(AuthorityTypeEnum.RESOURCE, OTHER_BUTTON_ID),
                authority(AuthorityTypeEnum.RESOURCE, ORPHAN_RESOURCE_ID)));
        when(menuResourceSnapshotPort.findMenus(menuType))
                .thenReturn(Lists.newArrayList(pcMenu(), otherTypeMenu()));

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, menuType);

        assertThat(result.getMenuIdList()).containsExactly(PC_MENU_ID, OTHER_MENU_ID);
        assertThat(result.getButtonIdList()).containsExactly(PC_BUTTON_ID, OTHER_BUTTON_ID);
        assertThat(result.getApiIdList()).containsExactly(PC_API_ID);
        verify(menuResourceSnapshotPort, times(1)).findMenus(menuType);
        verify(menuResourceSnapshotPort, never()).findResourcesByIds(anyList());
    }

    @Test
    void getApplicationResourceReturnsEmptyListsWhenNoMenuExistsForTheRequestedMenuType() {
        when(applicationResourceMapper.selectList(any())).thenReturn(Lists.newArrayList(
                authority(AuthorityTypeEnum.MENU, OTHER_MENU_ID),
                authority(AuthorityTypeEnum.RESOURCE, OTHER_BUTTON_ID)));
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Collections.emptyList());

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getMenuIdList()).isEmpty();
        assertThat(result.getButtonIdList()).isEmpty();
        assertThat(result.getApiIdList()).isEmpty();
    }

    @Test
    void getApplicationResourceLeavesResourceListsNullWhenTheApplicationHasNoResourceAuthority() {
        when(applicationResourceMapper.selectList(any()))
                .thenReturn(Lists.newArrayList(authority(AuthorityTypeEnum.MENU, PC_MENU_ID)));
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getMenuIdList()).containsExactly(PC_MENU_ID);
        assertThat(result.getButtonIdList()).isNull();
        assertThat(result.getApiIdList()).isNull();
    }

    @Test
    void getApplicationResourceLeavesMenuListNullWhenTheApplicationHasNoMenuAuthority() {
        when(applicationResourceMapper.selectList(any()))
                .thenReturn(Lists.newArrayList(authority(AuthorityTypeEnum.RESOURCE, PC_BUTTON_ID)));
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getMenuIdList()).isNull();
        assertThat(result.getButtonIdList()).containsExactly(PC_BUTTON_ID);
        assertThat(result.getApiIdList()).isEmpty();
    }

    @Test
    void getApplicationResourceLeavesEveryListNullWhenTheApplicationHasNoAuthority() {
        when(applicationResourceMapper.selectList(any())).thenReturn(Collections.emptyList());
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(Lists.newArrayList(pcMenu()));

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getMenuIdList()).isNull();
        assertThat(result.getButtonIdList()).isNull();
        assertThat(result.getApiIdList()).isNull();
    }

    private static MenuSnapshot pcMenu() {
        return MenuSnapshot.builder()
                .id(PC_MENU_ID).type(MENU_TYPE)
                .button(resource(PC_BUTTON_ID, "button", PC_MENU_ID))
                .api(resource(PC_API_ID, "api", PC_MENU_ID))
                .build();
    }

    private static MenuSnapshot pcChildMenu() {
        return MenuSnapshot.builder()
                .id(PC_CHILD_MENU_ID).type(MENU_TYPE)
                .button(resource(PC_CHILD_BUTTON_ID, "button", PC_CHILD_MENU_ID))
                .build();
    }

    private static MenuSnapshot otherTypeMenu() {
        return MenuSnapshot.builder()
                .id(OTHER_MENU_ID).type(OTHER_MENU_TYPE)
                .button(resource(OTHER_BUTTON_ID, "button", OTHER_MENU_ID))
                .build();
    }

    private static MenuResourceSnapshot resource(long id, String type, long menuId) {
        return MenuResourceSnapshot.builder().id(id).type(type).menuId(menuId).build();
    }

    private static ApplicationResource authority(AuthorityTypeEnum authorityType, long authorityId) {
        ApplicationResource authority = new ApplicationResource();
        authority.setAppId(APP_ID);
        authority.setAuthorityType(authorityType.name());
        authority.setAuthorityId(authorityId);
        return authority;
    }

    private static Set<Long> ids(Long... ids) {
        return new LinkedHashSet<>(Arrays.asList(ids));
    }
}
