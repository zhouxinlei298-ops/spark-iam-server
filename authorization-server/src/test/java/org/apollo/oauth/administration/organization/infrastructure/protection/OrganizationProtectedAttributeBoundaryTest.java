package org.apollo.oauth.administration.organization.infrastructure.protection;

import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.organization.application.service.OrganizationProtectedAttributeQueryService;
import org.apollo.oauth.administration.organization.domain.model.OrganizationProtectedAttributeConsistencyException;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.TestDynamicProtectedAttributeMappings;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.adapter.ProtectedFieldValueStoreAdapter;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.domain.model.common.AttributeCondition;
import org.apollo.protection.sdk.operation.ProtectionSearchTokenPreparer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组织保护属性Boundary测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrganizationProtectedAttributeBoundaryTest {

    private static final String PHYSICAL = "contactPhone";
    private static final String FIELD_CODE = "ORGANIZATION_CONTACT_PHONE";
    private static final org.apollo.protection.sdk.descriptor.ProtectionDescriptor DESCRIPTOR =
            new org.apollo.protection.sdk.descriptor.ProtectionDescriptor("organization", PHYSICAL,
                    "ORGANIZATION", FIELD_CODE, "ORGANIZATION_PROFILE_WRITE", "PHONE", "PHONE", "EXACT");

    @Mock
    private OrganizationAttributeRepository attributeRepository;
    @Mock
    private ProtectedFieldValueRepository projectionRepository;
    @Mock
    private ProtectionSearchTokenPreparer searchTokenPreparer;
    @Mock
    private DynamicProtectedAttributeCatalog catalog;
    private org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping mapping;

    private OrganizationProtectedAttributeReadMaskerImpl masker;
    private OrganizationProtectedAttributeQueryService queryService;

    @BeforeEach
    void setUp() {
        masker = new OrganizationProtectedAttributeReadMaskerImpl(catalog, projectionRepository, () -> "tenant-a");
        queryService = new OrganizationProtectedAttributeQueryService(attributeRepository, projectionRepository,
                searchTokenPreparer, catalog, () -> "tenant-a");
        mapping = TestDynamicProtectedAttributeMappings.contactPhone();
        when(catalog.findByPhysicalCode("ORGANIZATION", PHYSICAL)).thenReturn(mapping);
    }

    @Test
    void readReturnsProjectionMaskOnly() {
        OrganizationAttribute attribute = new OrganizationAttribute().setOrganizationId(1001L)
                .setFieldCode(PHYSICAL).setFieldValue("adp:v1:secret");
        ProtectedFieldValue projection = new ProtectedFieldValue().setOwnerId(1001L).setFieldCode(FIELD_CODE)
                .setMaskedValue("138****0000").setEqIdx("index");
        when(projectionRepository.list("tenant-a", "ORGANIZATION", Collections.singletonList(1001L)))
                .thenReturn(Collections.singletonList(projection));

        List<OrganizationAttribute> masked = masker.mask(Collections.singletonList(attribute));

        assertThat(masked).hasSize(1);
        assertThat(masked.get(0).getFieldValue()).isEqualTo("138****0000");
    }

    @Test
    void readFailsClosedWhenProjectionIsMissing() {
        OrganizationAttribute attribute = new OrganizationAttribute().setOrganizationId(1001L)
                .setFieldCode(PHYSICAL).setFieldValue("adp:v1:secret");
        when(projectionRepository.list("tenant-a", "ORGANIZATION", Collections.singletonList(1001L)))
                .thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> masker.mask(Collections.singletonList(attribute)))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute projection is missing or incomplete");
    }

    @Test
    void exactQueryUsesProjectionIndex() {
        when(searchTokenPreparer.prepareExactToken(any(), eq("13800000000"))).thenReturn("index");
        ProtectedFieldValue projection = new ProtectedFieldValue().setOwnerId(1001L);
        when(projectionRepository.listByEqIdx("tenant-a", "ORGANIZATION", FIELD_CODE, "index"))
                .thenReturn(Collections.singletonList(projection));

        List<Long> ids = queryService.findOwnerIds(Collections.singletonList(condition(1)));

        assertThat(ids).containsExactly(1001L);
        verify(attributeRepository, org.mockito.Mockito.never()).list(any(com.baomidou.mybatisplus.core.conditions.query.QueryWrapper.class));
    }

    @Test
    void exactQueryRejectsLikeBeforeSql() {
        assertThatThrownBy(() -> queryService.findOwnerIds(Collections.singletonList(condition(5))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only supports EQ");
    }

    @Test
    void nullFieldCodesDeletesAllProjections() {
        ProtectedFieldValueStoreAdapter adapter = new ProtectedFieldValueStoreAdapter(projectionRepository);

        adapter.delete("tenant-a", "ORGANIZATION", 1001L, null);

        verify(projectionRepository).deleteAll("tenant-a", "ORGANIZATION", 1001L);
        verify(projectionRepository, org.mockito.Mockito.never()).delete(anyString(), anyString(), any(), any());
    }

    private AttributeCondition condition(int type) {
        AttributeCondition condition = new AttributeCondition();
        condition.setFieldCode(PHYSICAL);
        condition.setCondition(type);
        condition.setActualValue("13800000000");
        return condition;
    }

}
