package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceMapper;
import com.google.common.collect.Lists;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationResourceRepositoryImplTest {

    private static final String APP_ID = "1";
    private static final String MENU_TYPE = "PC";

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
    void saveOnlyReplacesCurrentMenuTypeAuthorities() {
        List<MenuSnapshot> currentMenus = Lists.newArrayList(
                MenuSnapshot.builder().id(11L).build(),
                MenuSnapshot.builder().id(12L).build());
        List<ResourceIdentitySnapshot> currentResources = Lists.newArrayList(
                ResourceIdentitySnapshot.builder().id(21L).build(),
                ResourceIdentitySnapshot.builder().id(22L).build());
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(currentMenus);
        when(menuResourceSnapshotPort.findResourcesByIds(Lists.newArrayList(11L, 12L))).thenReturn(currentResources);
        when(applicationResourceMapper.delete(org.mockito.ArgumentMatchers.any())).thenReturn(0);

        assertThat(repository.saveApplicationResourceBatch(APP_ID, MENU_TYPE, null, null)).isTrue();

        ArgumentCaptor<LambdaQueryWrapper<ApplicationResource>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(applicationResourceMapper).delete(wrapperCaptor.capture());
        LambdaQueryWrapper<ApplicationResource> wrapper = wrapperCaptor.getValue();
        assertThat(wrapper.getSqlSegment()).contains("app_id").contains("authority_id");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(APP_ID, 11L, 12L, 21L, 22L)
                .doesNotContain(31L, 32L, 41L, 42L);
    }

    @Test
    void getApplicationResourceOnlyReturnsCurrentMenuTypeResources() {
        List<MenuSnapshot> currentMenus = Lists.newArrayList(MenuSnapshot.builder().id(11L).build());
        List<ResourceIdentitySnapshot> currentResources = Lists.newArrayList(
                ResourceIdentitySnapshot.builder().id(21L).type("button").build(),
                ResourceIdentitySnapshot.builder().id(22L).type("api").build());
        List<ResourceIdentitySnapshot> authorizedResources = Lists.newArrayList(
                ResourceIdentitySnapshot.builder().id(21L).type("button").build(),
                ResourceIdentitySnapshot.builder().id(22L).type("api").build(),
                ResourceIdentitySnapshot.builder().id(31L).type("button").build());
        ApplicationResource menuAuthority = new ApplicationResource();
        menuAuthority.setAuthorityType("MENU");
        menuAuthority.setAuthorityId(11L);
        ApplicationResource buttonAuthority = new ApplicationResource();
        buttonAuthority.setAuthorityType("RESOURCE");
        buttonAuthority.setAuthorityId(21L);
        ApplicationResource apiAuthority = new ApplicationResource();
        apiAuthority.setAuthorityType("RESOURCE");
        apiAuthority.setAuthorityId(22L);
        ApplicationResource otherTypeAuthority = new ApplicationResource();
        otherTypeAuthority.setAuthorityType("RESOURCE");
        otherTypeAuthority.setAuthorityId(31L);
        when(applicationResourceMapper.selectList(org.mockito.ArgumentMatchers.any())).thenReturn(
                Lists.newArrayList(menuAuthority, buttonAuthority, apiAuthority, otherTypeAuthority));
        when(menuResourceSnapshotPort.findMenus(MENU_TYPE)).thenReturn(currentMenus);
        when(menuResourceSnapshotPort.findResourcesByIds(Lists.newArrayList(21L, 22L, 31L))).thenReturn(authorizedResources);
        when(menuResourceSnapshotPort.findResourcesByIds(Lists.newArrayList(11L))).thenReturn(currentResources);

        ApplicationResourceBO result = repository.getApplicationResource(APP_ID, MENU_TYPE);

        assertThat(result.getMenuIdList()).containsExactly(11L);
        assertThat(result.getButtonIdList()).containsExactly(21L);
        assertThat(result.getApiIdList()).containsExactly(22L);
    }
}
