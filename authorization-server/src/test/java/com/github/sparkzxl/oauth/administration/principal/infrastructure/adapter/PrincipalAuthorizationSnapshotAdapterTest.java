package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.MenuSnapshotViewAssembler;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.UserSummarySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrincipalAuthorizationSnapshotAdapterTest {
    private final MenuRepository menus = mock(MenuRepository.class);
    private final ResourceRepository resources = mock(ResourceRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final MenuResourceSnapshotAdapter menuAdapter = new MenuResourceSnapshotAdapter(menus, resources);
    private final UserSummarySnapshotAdapter userAdapter = new UserSummarySnapshotAdapter(users);

    @Test
    void menuSnapshotIsDetachedAndPreservesExistingViewContract() {
        Resource resource = new Resource().setId(5L).setType("api").setPath("/test")
                .setTenantId("tenant-a").setStatus(true).setIsDelete(false).setDescribe("description");
        MenuInfoTree menu = new MenuInfoTree();
        menu.setId(1L); menu.setParentId(0L); menu.setSort(3); menu.setLabel("test");
        menu.setHidden(true); menu.setType("PC"); menu.setCode("test-menu");
        menu.setApiList(Collections.singletonList(resource)); menu.setButtonList(Collections.emptyList());
        when(menus.findMenuTreeList(any(Menu.class))).thenReturn(Collections.singletonList(menu));
        List<MenuSnapshot> snapshots = menuAdapter.findMenus("PC");
        ArgumentCaptor<Menu> filter = ArgumentCaptor.forClass(Menu.class);
        verify(menus).findMenuTreeList(filter.capture());
        assertThat(filter.getValue().getType()).isEqualTo("PC");
        MenuInfoTree view = MenuSnapshotViewAssembler.toViews(snapshots).get(0);
        Object viewJson = JsonUtils.getJson().toJavaObject(view, Object.class);
        Object menuJson = JsonUtils.getJson().toJavaObject(menu, Object.class);
        assertThat(viewJson).isEqualTo(menuJson);
        resource.setPath("/changed"); menu.setLabel("changed");
        assertThat(snapshots.get(0).getLabel()).isEqualTo("test");
        assertThat(snapshots.get(0).getApis().get(0).getPath()).isEqualTo("/test");
        assertThatThrownBy(() -> snapshots.clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> snapshots.get(0).getApis().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void missingMenusAndResourcesRemainEmpty() {
        when(menus.findMenuTreeList(any(Menu.class))).thenReturn(Collections.emptyList());
        when(resources.listMapByIds(Arrays.asList(99L))).thenReturn(Collections.emptyMap());
        assertThat(menuAdapter.findMenus("PC")).isEmpty();
        assertThat(menuAdapter.findResourcesByIds(Arrays.asList(99L))).isEmpty();
    }

    @Test
    void resourceLookupProjectsOnlyIdentityAndType() {
        when(resources.listMapByIds(Arrays.asList(5L))).thenReturn(Collections.singletonMap("api",
                Collections.singletonList(new Resource().setId(5L).setType("api").setPath("/private"))));
        assertThat(menuAdapter.findResourcesByIds(Arrays.asList(5L)))
                .containsExactly(ResourceIdentitySnapshot.builder().id(5L).type("api").build());
    }

    @Test
    void usersRemainTenantScopedAndMissingUserRemainsNull() {
        when(users.getByTenantIdAndUsername("tenant-a", "missing")).thenReturn(null);
        assertThat(userAdapter.getByTenantIdAndUsername("tenant-a", "missing")).isNull();
        User entity = new User().setId(9L).setTenantId("tenant-a").setUsername("alice").setName("Alice");
        when(users.listByIds(Arrays.asList(9L, 10L))).thenReturn(Collections.singletonList(entity));
        List<UserSummarySnapshot> snapshots = userAdapter.listByIds(Arrays.asList(9L, 10L));
        entity.setName("changed");
        assertThat(snapshots).containsExactly(UserSummarySnapshot.builder().id(9L).tenantId("tenant-a")
                .username("alice").name("Alice").build());
        assertThatThrownBy(() -> snapshots.clear()).isInstanceOf(UnsupportedOperationException.class);
    }
}
