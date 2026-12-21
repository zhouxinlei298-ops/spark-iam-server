package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oauth.administration.platform.application.model.AreaSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AreaRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 地区管理新建修复：手工新建须补齐非空排序列并设置可删除的自定义区划语义。
 */
@ExtendWith(MockitoExtension.class)
class AreaServiceImplTest {

    @Mock
    private AreaRepository areaRepository;

    private AreaServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AreaServiceImpl(areaRepository, new ObjectMapper());
    }

    @Test
    void saveFillsSortAndCustomAreaDefaultsWhenRequestOmitsThem() {
        when(areaRepository.save(any(Area.class))).thenReturn(true);
        AreaSaveDTO request = validRequest();

        assertThat(service.save(request)).isTrue();

        ArgumentCaptor<Area> captor = ArgumentCaptor.forClass(Area.class);
        verify(areaRepository).save(captor.capture());
        Area saved = captor.getValue();
        assertThat(saved.getSort()).isEqualTo(0);
        assertThat(saved.getIsCustom()).isEqualTo(1);
        assertThat(saved.getIsExpire()).isEqualTo(0);
        assertThat(saved.getValue()).isEqualTo("110199");
    }

    @Test
    void saveKeepsExplicitSort() {
        when(areaRepository.save(any(Area.class))).thenReturn(true);
        AreaSaveDTO request = validRequest().setSort(7);

        assertThat(service.save(request)).isTrue();

        ArgumentCaptor<Area> captor = ArgumentCaptor.forClass(Area.class);
        verify(areaRepository).save(captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(7);
    }

    @Test
    void saveRejectsMissingRequiredLevelBeforeDatabaseInsert() {
        AreaSaveDTO request = validRequest().setLevel(null);

        assertThatThrownBy(() -> service.save(request)).isInstanceOf(RuntimeException.class);
    }

    @Test
    void saveKeepsExplicitIsCustom() {
        when(areaRepository.save(any(Area.class))).thenReturn(true);
        AreaSaveDTO request = validRequest().setIsCustom(0);

        assertThat(service.save(request)).isTrue();

        ArgumentCaptor<Area> captor = ArgumentCaptor.forClass(Area.class);
        verify(areaRepository).save(captor.capture());
        // 显式传入的地区类型（含 0=国标）必须原样保留，不得被默认值覆盖
        assertThat(captor.getValue().getIsCustom()).isEqualTo(0);
    }

    private AreaSaveDTO validRequest() {
        return new AreaSaveDTO()
                .setPid("110000")
                .setValue("110199")
                .setLabel("T1走查区")
                .setLevel(3)
                .setStatus(Boolean.TRUE);
    }
}
