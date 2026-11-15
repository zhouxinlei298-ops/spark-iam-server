package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.AbstractWrapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import java.util.Collections;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PasswordBlockMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 泄露密码名单仓储测试：候选明文只在应用内比对，绝不作为 SQL 参数绑定（DEBUG SQL 日志 / 数据库审计不落明文）。
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
class PasswordBlockRepositoryImplTest {

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), PasswordBlock.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void candidatePasswordIsComparedInMemoryAndNeverBoundAsSqlParameter() {
        PasswordBlockMapper mapper = mock(PasswordBlockMapper.class);
        PasswordBlockRepositoryImpl repository = new PasswordBlockRepositoryImpl();
        ReflectionTestUtils.setField(repository, "baseMapper", mapper);
        when(mapper.selectList(any())).thenReturn(Collections.singletonList(new PasswordBlock().setBlockList("123456")));

        assertThat(repository.containsEnabled("123456")).isTrue();
        assertThat(repository.containsEnabled("Strong@2026x")).isFalse();
        assertThat(repository.containsEnabled("")).isFalse();

        ArgumentCaptor<Wrapper<PasswordBlock>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(mapper, times(2)).selectList(captor.capture());
        List<Wrapper<PasswordBlock>> wrappers = captor.getAllValues();
        for (Wrapper<PasswordBlock> wrapper : wrappers) {
            assertThat(((AbstractWrapper<?, ?, ?>) wrapper).getParamNameValuePairs().values())
                    .doesNotContain("123456", "Strong@2026x");
        }
    }
}
