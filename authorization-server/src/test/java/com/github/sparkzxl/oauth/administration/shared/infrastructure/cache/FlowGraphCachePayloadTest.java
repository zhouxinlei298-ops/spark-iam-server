package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.cache.serializer.RedisObjectSerializer;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowEdge;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowExecution;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.PlatformFlowGroup;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Flow 图行缓存载荷的序列化契约测试（C3-2）。
 *
 * <p>与租户策略缓存同源约束：框架 {@code RedisObjectSerializer} 只给非 final 类型加最外层类型包装，
 * 因此缓存值是 {@code ArrayList<实体>}（非 final），不能是自定义 final 复合对象。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
class FlowGraphCachePayloadTest {

    private final RedisObjectSerializer serializer = new RedisObjectSerializer();

    @Test
    void cachedGraphRowsMustBeNonFinalSoTypeInformationIsWritten() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""),
                PlatformFlowExecution.class);
        assertThat(Modifier.isFinal(PlatformFlowExecution.class.getModifiers())).isFalse();
        assertThat(Modifier.isFinal(PlatformFlowEdge.class.getModifiers())).isFalse();
        assertThat(Modifier.isFinal(PlatformFlowGroup.class.getModifiers())).isFalse();
    }

    @Test
    void graphRowListRoundTripsThroughRedisObjectSerializer() {
        List<PlatformFlowExecution> rows = new ArrayList<>(Collections.singletonList(
                new PlatformFlowExecution().setId(101L).setFlowDefinitionId(101L).setFlowNodeKey("password")));

        Object restored = serializer.deserialize(serializer.serialize(rows));

        assertThat(restored).isInstanceOf(List.class);
        List<?> restoredRows = (List<?>) restored;
        assertThat(restoredRows).hasSize(1);
        assertThat(restoredRows.get(0)).isInstanceOf(PlatformFlowExecution.class);
        assertThat(((PlatformFlowExecution) restoredRows.get(0)).getFlowNodeKey()).isEqualTo("password");
    }
}
