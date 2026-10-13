package org.apollo.oauth.administration.organization.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.Collections;
import java.util.List;
import org.apollo.oauth.administration.organization.application.model.OrganizationProtectedAttributeWriteResult;
import org.apollo.oauth.administration.organization.domain.model.OrganizationProtectedAttributeConsistencyException;
import org.apollo.oauth.administration.organization.domain.repository.OrganizationAttributeRepository;
import org.apollo.oauth.administration.organization.infrastructure.entity.OrganizationAttribute;
import org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeCatalog;
import org.apollo.oauth.administration.protection.domain.model.TestDynamicProtectedAttributeMappings;
import org.apollo.oauth.protection.projection.domain.repository.ProtectedFieldValueRepository;
import org.apollo.oauth.protection.projection.infrastructure.entity.ProtectedFieldValue;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttribute;
import org.apollo.oauth.administration.shared.domain.model.attribute.ExtendedAttributeField;
import org.apollo.protection.sdk.descriptor.ProtectionDescriptor;
import org.apollo.protection.sdk.operation.PreparedProtection;
import org.apollo.protection.sdk.operation.ProtectionWritePreparer;
import org.apollo.protection.sdk.projection.ProtectedFieldValueStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组织保护属性Coordinator测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrganizationProtectedAttributeCoordinatorTest {

    private static final String PHYSICAL = "contactPhone";
    private static final String FIELD_CODE = "ORGANIZATION_CONTACT_PHONE";

    @Mock
    private OrganizationAttributeRepository attributeRepository;
    @Mock
    private ProtectedFieldValueRepository projectionRepository;
    @Mock
    private ProtectedFieldValueStore projectionStore;
    @Mock
    private ProtectionWritePreparer writePreparer;
    @Mock
    private DynamicProtectedAttributeCatalog catalog;
    private org.apollo.oauth.administration.protection.domain.model.DynamicProtectedAttributeMapping mapping;

    private ProtectionDescriptor descriptor;
    private OrganizationProtectedAttributeCoordinator coordinator;

    @BeforeEach
    void setUp() {
        descriptor = new ProtectionDescriptor("organization", PHYSICAL, "ORGANIZATION", FIELD_CODE,
                "ORGANIZATION_PROFILE_WRITE", "PHONE", "PHONE", "EXACT");
        mapping = TestDynamicProtectedAttributeMappings.contactPhone();
        coordinator = new OrganizationProtectedAttributeCoordinator(attributeRepository, projectionRepository,
                projectionStore, writePreparer, catalog, () -> "tenant-a");
        when(catalog.findByPhysicalCode("ORGANIZATION", PHYSICAL)).thenReturn(mapping);
        when(catalog.listByOwnerType("ORGANIZATION")).thenReturn(Collections.singletonList(mapping));
    }

    @Test
    void protectsNewPlaintextAndWritesProjectionForOrganizationOwner() {
        PreparedProtection prepared = prepared("adp:v1:new", "138****0000");
        when(attributeRepository.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        when(projectionRepository.list(anyString(), anyString(), anyCollection())).thenReturn(Collections.emptyList());
        when(writePreparer.prepare(eq("1001"), eq(descriptor), eq("13800000000"))).thenReturn(prepared);

        OrganizationProtectedAttributeWriteResult result = coordinator.save(request("13800000000", true));

        assertThat(result.getProtectedUpdated()).isEqualTo(1);
        verify(projectionStore).replace("tenant-a", "ORGANIZATION", 1001L, prepared);
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(attributeRepository).saveAttributeBatch(captor.capture());
        assertThat(captor.getValue().getFieldList()).extracting(ExtendedAttributeField::getFieldValue)
                .containsExactly("adp:v1:new");
    }

    @Test
    void maskedEchoPreservesExistingCiphertext() {
        existingAttribute("adp:v1:old");
        projection("138****0000");
        when(writePreparer.prepare(anyString(), any(), anyString())).thenThrow(new IllegalStateException());

        OrganizationProtectedAttributeWriteResult result = coordinator.save(request("138****0000", true));

        assertThat(result.getProtectedPreserved()).isEqualTo(1);
        verify(projectionStore, never()).replace(anyString(), anyString(), any(), any());
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(attributeRepository).saveAttributeBatch(captor.capture());
        assertThat(captor.getValue().getOwnerId()).isEqualTo(1001L);
        assertThat(captor.getValue().getFieldList()).isEmpty();
    }

    @Test
    void missingAndBlankExistingValuesDoNotUpdate() {
        existingAttribute("adp:v1:old");
        projection("138****0000");

        OrganizationProtectedAttributeWriteResult missing = coordinator.save(request(null, false));
        assertThat(missing.getProtectedAbsent()).isEqualTo(1);

        OrganizationProtectedAttributeWriteResult blank = coordinator.save(request(" ", true));
        assertThat(blank.getProtectedAbsent()).isEqualTo(1);

        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
        verify(projectionStore, never()).replace(anyString(), anyString(), any(), any());
    }

    @Test
    void newBlankValueRemainsOrdinaryEmptyValue() {
        when(attributeRepository.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        when(projectionRepository.list(anyString(), anyString(), anyCollection())).thenReturn(Collections.emptyList());

        OrganizationProtectedAttributeWriteResult result = coordinator.save(request("", true));

        assertThat(result.getProtectedAbsent()).isEqualTo(1);
        ArgumentCaptor<ExtendedAttribute> captor = ArgumentCaptor.forClass(ExtendedAttribute.class);
        verify(attributeRepository).saveAttributeBatch(captor.capture());
        assertThat(captor.getValue().getFieldList()).hasSize(1)
                .first().extracting(ExtendedAttributeField::getFieldValue).isEqualTo(null);
    }

    @Test
    void failsClosedWhenExistingCiphertextHasNoProjection() {
        existingAttribute("adp:v1:old");
        when(projectionRepository.list(anyString(), anyString(), anyCollection())).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> coordinator.save(request(null, false)))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute projection is missing or incomplete");
    }

    @Test
    void failsClosedWhenExistingBusinessValueIsNotEnvelope() {
        existingAttribute("13800000000");
        projection("138****0000");

        assertThatThrownBy(() -> coordinator.save(request(null, false)))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute business value is not a protected envelope");
    }

    @Test
    void rejectsEnvelopeInput() {
        when(attributeRepository.list(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        when(projectionRepository.list(anyString(), anyString(), anyCollection())).thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> coordinator.save(request("adp:v1:input", true)))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute input must not be a ciphertext envelope");
    }

    @Test
    void directSaveRejectsDuplicateProtectedAttributeRow() {
        when(attributeRepository.getOne(any(LambdaQueryWrapper.class))).thenReturn(existingAttribute());
        when(projectionRepository.get("tenant-a", "ORGANIZATION", 1001L, FIELD_CODE)).thenReturn(null);

        assertThatThrownBy(() -> coordinator.prepareSave(new OrganizationAttribute()
                .setOrganizationId(1001L).setFieldCode(PHYSICAL).setFieldValue("13800000000")))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute already exists; use update");
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void directSaveRejectsUnmatchedMaskedValue() {
        when(attributeRepository.getOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(projectionRepository.get("tenant-a", "ORGANIZATION", 1001L, FIELD_CODE)).thenReturn(null);

        assertThatThrownBy(() -> coordinator.prepareSave(new OrganizationAttribute()
                .setOrganizationId(1001L).setFieldCode(PHYSICAL).setFieldValue("138****0000")))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization protected attribute input must not be an unmatched masked value");
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void directUpdatePreservesMaskedEchoCiphertext() {
        when(attributeRepository.getById(20L)).thenReturn(existingAttribute());
        ProtectedFieldValue projection = new ProtectedFieldValue().setTenantId("tenant-a")
                .setOwnerType("ORGANIZATION").setOwnerId(1001L).setFieldCode(FIELD_CODE)
                .setMaskedValue("138****0000").setEqIdx("index");
        when(projectionRepository.get("tenant-a", "ORGANIZATION", 1001L, FIELD_CODE)).thenReturn(projection);

        OrganizationProtectedAttributeCoordinator.DirectUpdate result = coordinator.prepareUpdate(
                new OrganizationAttribute().setId(20L).setFieldValue("138****0000"));

        assertThat(result.isUpdateFieldValue()).isFalse();
        assertThat(result.getAttribute().getFieldValue()).isEqualTo("138****0000");
        verify(projectionStore, never()).replace(anyString(), anyString(), any(), any());
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
    }

    @Test
    void directUpdateRejectsChangingNormalAttributeToProtectedAttribute() {
        when(attributeRepository.getById(20L)).thenReturn(existingAttribute().setFieldCode("normalField"));

        assertThatThrownBy(() -> coordinator.prepareUpdate(new OrganizationAttribute()
                .setId(20L).setFieldCode(PHYSICAL).setFieldValue("13800000000")))
                .isInstanceOf(OrganizationProtectedAttributeConsistencyException.class)
                .hasMessage("organization attribute cannot be changed into a protected attribute");
        verify(writePreparer, never()).prepare(anyString(), any(), anyString());
        verify(projectionStore, never()).replace(anyString(), anyString(), any(), any());
    }

    @Test
    void deletingOneAttributeRemovesOnlyItsProjection() {
        OrganizationAttribute attribute = new OrganizationAttribute().setId(20L)
                .setOrganizationId(1001L).setFieldCode(PHYSICAL);
        when(attributeRepository.getById(20L)).thenReturn(attribute);
        when(attributeRepository.removeById(20L)).thenReturn(true);

        boolean deleted = coordinator.deleteAttribute(20L);

        assertThat(deleted).isTrue();
        verify(projectionStore).delete("tenant-a", "ORGANIZATION", 1001L, Collections.singleton(FIELD_CODE));
    }

    @Test
    void deletingOwnerRemovesAllProjections() {
        coordinator.deleteByOwnerId(1001L);

        verify(attributeRepository).deleteAttributeByOwnerId(1001L);
        verify(projectionStore).delete("tenant-a", "ORGANIZATION", 1001L, null);
    }

    @Test
    void physicallyDeletingOwnerRemovesAllProjections() {
        coordinator.deletePhysicalByOwnerId(1001L);

        verify(attributeRepository).deletePhysicalAttributeByOwnerId(1001L);
        verify(projectionStore).delete("tenant-a", "ORGANIZATION", 1001L, null);
    }

    private ExtendedAttribute request(String value, boolean present) {
        ExtendedAttributeField field = new ExtendedAttributeField()
                .setFieldCode(PHYSICAL).setFieldName("联系电话").setFieldValue(value)
                .setRequestPresent(present).setDefaultValueApplied(false);
        return new ExtendedAttribute().setOwnerId(1001L).setFieldList(Collections.singletonList(field));
    }

    private void existingAttribute(String value) {
        OrganizationAttribute attribute = new OrganizationAttribute().setId(20L)
                .setOrganizationId(1001L).setFieldCode(PHYSICAL).setFieldValue(value);
        when(attributeRepository.list(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(attribute));
    }

    private OrganizationAttribute existingAttribute() {
        return new OrganizationAttribute().setId(20L).setOrganizationId(1001L)
                .setFieldCode(PHYSICAL).setFieldValue("adp:v1:old");
    }

    private void projection(String maskedValue) {
        ProtectedFieldValue value = new ProtectedFieldValue().setTenantId("tenant-a")
                .setOwnerType("ORGANIZATION").setOwnerId(1001L).setFieldCode(FIELD_CODE)
                .setMaskedValue(maskedValue).setEqIdx("index");
        when(projectionRepository.list(anyString(), anyString(), anyCollection()))
                .thenReturn(Collections.singletonList(value));
    }

    private PreparedProtection prepared(String ciphertext, String maskedValue) {
        return new PreparedProtection(descriptor, ciphertext, maskedValue, "index", "provider",
                "1", 1, 1);
    }
}
