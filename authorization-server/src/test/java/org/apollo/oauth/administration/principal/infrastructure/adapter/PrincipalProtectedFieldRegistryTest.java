package org.apollo.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.List;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.mapper.UserMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.SocialUserMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseAuthMapper;
import org.apollo.oauth.administration.principal.infrastructure.mapper.EnterpriseSubjectMapper;
import org.apollo.oauth.administration.platform.infrastructure.adapter.BusinessProtectedEntityRegistryImpl;
import org.apollo.oauth.administration.platform.infrastructure.adapter.ProtectedEntityRegistration;
import org.apollo.oauth.administration.platform.infrastructure.adapter.ProtectedFieldBulkBusinessGateway;
import org.apollo.oauth.protection.catalog.ClassPathProtectionCatalogLoader;
import org.apollo.oauth.protection.catalog.ProtectedEntityCatalog;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
import org.apollo.protection.sdk.exception.ProtectedWriteException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PrincipalProtectedFieldRegistryTest {
    private final UserMapper users = mock(UserMapper.class);
    private final ProtectedEntityScanner scanner = new ProtectedEntityScanner();
    private final PrincipalProtectedFieldRegistry provider = new PrincipalProtectedFieldRegistry(scanner, users,
            mock(SocialUserMapper.class), mock(EnterpriseMapper.class), mock(EnterpriseAuthMapper.class),
            mock(EnterpriseSubjectMapper.class));
    private final ProtectedEntityCatalog catalog = new ClassPathProtectionCatalogLoader(new DataProtectionAdapterProperties()).load();
    private final ProtectedFieldBulkBusinessGateway gateway = new ProtectedFieldBulkBusinessGateway(catalog, Collections.singletonList(provider));

    private void register() {
        new ProtectedEntityRegistration(scanner, catalog,
                new BusinessProtectedEntityRegistryImpl(Collections.singletonList(provider))).register();
    }

    @Test
    void registersAllExistingBusinessTypesWithReadOnlyDescriptors() {
        assertThat(provider.descriptors()).extracting("entityName")
                .containsExactly("user", "socialUser", "enterprise", "enterpriseAuth", "enterpriseSubject");
        assertThatThrownBy(() -> provider.descriptors().clear()).isInstanceOf(UnsupportedOperationException.class);
        register();
        assertThat(scanner.getEntityClass("USER")).isEqualTo(User.class);
        assertThat(gateway.supports("USER")).isTrue();
        assertThat(gateway.supports("unregistered")).isFalse();
    }

    @Test
    @SuppressWarnings("unchecked")
    void cursorReadRemainsOrderedAndLimitIsBounded() {
        when(users.selectList(any())).thenReturn(Collections.singletonList(new User().setId(42L)));
        assertThat(gateway.nextOwnerIds("USER", 10L, 9999)).containsExactly(42L);
        ArgumentCaptor<QueryWrapper> capture = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(users).selectList(capture.capture());
        assertThat(capture.getValue().getSqlSegment()).contains("id >", "ORDER BY id ASC", "LIMIT 1000");
        assertThat(capture.getValue().getSqlSelect()).isEqualTo("id");
    }

    @Test
    void fieldReadAndWriteUseOriginalScannerAndSingleFieldEntity() {
        register();
        String fieldCode = catalog.descriptors().stream().filter(d -> "user".equals(d.getEntityName())).findFirst().get()
                .getDescriptors().stream().filter(d -> "phoneNumber".equals(d.getFieldName())).findFirst().get().getFieldCode();
        when(users.selectById(42L)).thenReturn(new User().setId(42L).setPhoneNumber("13800000000"));
        assertThat(gateway.readFieldValue("USER", 42L, fieldCode)).isEqualTo("13800000000");
        when(users.updateById(any(User.class))).thenReturn(1);
        gateway.writeFieldValue("USER", 42L, fieldCode, "encrypted-value");
        ArgumentCaptor<User> capture = ArgumentCaptor.forClass(User.class);
        verify(users).updateById(capture.capture());
        assertThat(capture.getValue().getId()).isEqualTo(42L);
        assertThat(capture.getValue().getPhoneNumber()).isEqualTo("encrypted-value");
        assertThat(capture.getValue().getUsername()).isNull();
        assertThat(capture.getValue().getEmail()).isNull();
    }

    @Test
    void unsupportedOwnerAndRejectedWriteFailClosed() {
        assertThatThrownBy(() -> gateway.nextOwnerIds("UNKNOWN", 0L, 10)).isInstanceOf(ProtectedWriteException.class);
        assertThatThrownBy(() -> gateway.readFieldValue("USER", null, "phone")).isInstanceOf(ProtectedWriteException.class);
        register();
        String fieldCode = catalog.descriptors().stream().filter(d -> "user".equals(d.getEntityName())).findFirst().get()
                .getDescriptors().get(0).getFieldCode();
        when(users.updateById(any(User.class))).thenReturn(0);
        assertThatThrownBy(() -> gateway.writeFieldValue("USER", 42L, fieldCode, "value"))
                .isInstanceOf(ProtectedWriteException.class).hasMessageContaining("rejected");
    }
}
