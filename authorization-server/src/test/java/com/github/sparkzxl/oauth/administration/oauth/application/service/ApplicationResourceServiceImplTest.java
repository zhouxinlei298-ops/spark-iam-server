package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用菜单资源保存的事务边界与 menuType 透传约束。
 *
 * <p>删除旧授权与写入新授权必须在同一事务内；仓库层已按当前菜单类型校验与收敛范围。
 *
 * @author zhouxinlei
 * @since 2026-12-07
 */
class ApplicationResourceServiceImplTest {

    @Test
    void saveApplicationResourceBatchRunsInTransaction() throws NoSuchMethodException {
        Transactional transactional = ApplicationResourceServiceImpl.class
                .getMethod("saveApplicationResourceBatch", ApplicationResourceSaveDTO.class)
                .getAnnotation(Transactional.class);

        assertThat(transactional).isNotNull();
        assertThat(transactional.rollbackFor()).containsExactly(Exception.class);
    }

    @Test
    void saveApplicationResourceBatchPassesMenuTypeAndSelectionToRepository() {
        ApplicationResourceRepository repository = mock(ApplicationResourceRepository.class);
        ApplicationResourceServiceImpl service = new ApplicationResourceServiceImpl(
                repository, mock(MenuResourceSnapshotPort.class));
        Set<Long> menuIds = ids(11L);
        Set<Long> resourceIds = ids(21L, 22L);
        ApplicationResourceSaveDTO saveDto = new ApplicationResourceSaveDTO()
                .setAppId("AP20261016101")
                .setMenuType("PC")
                .setMenuIds(menuIds)
                .setResourceIds(resourceIds);
        when(repository.saveApplicationResourceBatch("AP20261016101", "PC", resourceIds, menuIds)).thenReturn(true);

        assertThat(service.saveApplicationResourceBatch(saveDto)).isTrue();

        verify(repository).saveApplicationResourceBatch("AP20261016101", "PC", resourceIds, menuIds);
    }

    private static Set<Long> ids(Long... ids) {
        return new LinkedHashSet<>(Arrays.asList(ids));
    }
}
