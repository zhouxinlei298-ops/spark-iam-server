package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 基本资料更新保留版本条件与字段白名单，联系方式缺省和清空不得混淆。
 * @author zhouxinlei
 * @since 2026-10-16
 */
class UserRepositoryProfileUpdateTest {
    private final UserMapper mapper = mock(UserMapper.class);
    private final UserRepositoryImpl repository = new UserRepositoryImpl();

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
        ReflectionTestUtils.setField(repository, "baseMapper", mapper);
    }

    @Test
    void preservesUnsubmittedContactsAndUsesTheCurrentVersion() {
        when(mapper.update(isNull(), any())).thenReturn(1);
        User user = new User().setId(42L).setVersion(3).setName("New name")
                .setEmail("ignored@example.test").setPhoneNumber("ignored").setTenantId("tenant-a");

        assertThat(repository.updateProfile(user, Collections.emptyMap())).isTrue();

        LambdaUpdateWrapper<User> update = capturedUpdate();
        assertThat(update.getSqlSegment()).contains("id =", "version =");
        assertThat(update.getSqlSet()).contains("name=", "org_id=", "version=")
                .doesNotContain("email=", "phone_number=", "position_status=", "password=", "tenant_id=",
                        "user_code=", "email_verified=", "phone_number_verified=");
        assertThat(update.getParamNameValuePairs()).containsValues(42L, 3, 4, "New name");
        assertThat(user.getVersion()).isEqualTo(3);
    }

    @Test
    void writesOnlyExplicitContactsIncludingNullClears() {
        when(mapper.update(isNull(), any())).thenReturn(1);
        Map<String, String> contactUpdates = new HashMap<>();
        contactUpdates.put(ProtectedFieldCode.USER_EMAIL, "m***@example.test");
        contactUpdates.put(ProtectedFieldCode.USER_PHONE, null);

        assertThat(repository.updateProfile(new User().setId(42L).setVersion(3).setPositionStatus(2),
                contactUpdates)).isTrue();

        LambdaUpdateWrapper<User> update = capturedUpdate();
        assertThat(update.getSqlSet()).contains("email=", "phone_number=", "position_status=");
        assertThat(update.getParamNameValuePairs()).containsValues("m***@example.test", null, 2);
    }

    @Test
    void returnsFalseWhenTheVersionedUpdateDoesNotMatch() {
        when(mapper.update(isNull(), any())).thenReturn(0);
        assertThat(repository.updateProfile(new User().setId(42L).setVersion(3), Collections.emptyMap()))
                .isFalse();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private LambdaUpdateWrapper<User> capturedUpdate() {
        ArgumentCaptor<LambdaUpdateWrapper<User>> captor = ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        return captor.getValue();
    }
}
