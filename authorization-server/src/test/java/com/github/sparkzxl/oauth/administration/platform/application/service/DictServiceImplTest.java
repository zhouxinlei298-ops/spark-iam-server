package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictDTO;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 字典项分页查询条件测试。
 *
 * <p>管理端的「编码 / 名称」是搜索框语义：输入片段（如 {@code cit}）就应该命中 {@code city}。
 * 历史实现直接 {@code new QueryWrapper<>(entity)} 走等值匹配，因此这里锁住两件事：
 * 模糊字段不与等值条件叠加、空值不生成多余条件。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-29
 */
class DictServiceImplTest {

    private final DictRepository dictRepository = mock(DictRepository.class);

    private final DictServiceImpl dictService = new DictServiceImpl(dictRepository);

    @BeforeEach
    void setUp() {
        // LambdaQueryWrapper 需要表元数据，纯单测没有 MyBatis 启动阶段，手动初始化。
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), Dict.class);
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pageBuildsLikeConditionForDataCodeAndDataName() {
        when(dictRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(new Page<>());
        DictDTO dictDto = new DictDTO();
        dictDto.setDataType("area_level");
        dictDto.setDataCode("cit");
        dictDto.setDataName("  城  ");

        dictService.page(new Page<>(1, 10), dictDto);

        ArgumentCaptor<QueryWrapper<Dict>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(dictRepository).page(any(Page.class), captor.capture());
        QueryWrapper<Dict> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();

        assertThat(sql).contains("data_code LIKE", "data_name LIKE");
        assertThat(sql).doesNotContain("data_value LIKE");
        assertThat(sql).doesNotContain("data_code =", "data_name =");
        assertThat(wrapper.getParamNameValuePairs()).containsValue("%cit%").containsValue("%城%");
        // 实体字段由 MP 的 SQL 注入阶段合并（不在 getSqlSegment 里），必须直接断言实体：
        // 编码/名称被清空（避免 = 与 LIKE 叠加），category 等其余字段仍保留等值匹配
        assertThat(wrapper.getEntity().getDataCode()).isNull();
        assertThat(wrapper.getEntity().getDataName()).isNull();
        assertThat(wrapper.getEntity().getDataType()).isEqualTo("area_level");
        // 分页缺少 ORDER BY 时 MySQL 可能跨页重复/漏行，这里锁住稳定排序
        assertThat(sql).contains("ORDER BY");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pageTreatsBlankDataTypeAsNoFilter() {
        when(dictRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(new Page<>());
        DictDTO dictDto = new DictDTO();
        dictDto.setDataType("   ");

        dictService.page(new Page<>(1, 10), dictDto);

        ArgumentCaptor<QueryWrapper<Dict>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(dictRepository).page(any(Page.class), captor.capture());
        // 「全部类型」传空串时不能退化成 data_type = ''
        assertThat(captor.getValue().getEntity().getDataType()).isNull();
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void pageSkipsLikeWhenSearchFieldBlank() {
        when(dictRepository.page(any(Page.class), any(QueryWrapper.class))).thenReturn(new Page<>());
        DictDTO dictDto = new DictDTO();
        dictDto.setDataType("area_level");
        dictDto.setDataCode("   ");

        dictService.page(new Page<>(1, 10), dictDto);

        ArgumentCaptor<QueryWrapper<Dict>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(dictRepository).page(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).doesNotContain("data_code LIKE");
    }
}
