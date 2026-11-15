package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import java.util.Arrays;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictBatchSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictCategoryUpdateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.DictSaveDTO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictCategoryServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.application.service.DictServiceImpl;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictCategoryRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.DictRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Dict;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.DictCategory;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.repository.DictRepositoryImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 内置用途字典在普通CRUD、批量写入及分类删除路径中的保护测试。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
class OssPurposeDictionaryPolicyTest {

    @Test
    void fixedCodesRejectUnknownValuesAndPreservePublicAssetMeaning() {
        assertThat(OssPurposeEnum.values()).hasSize(4);
        assertThat(OssPurposeEnum.fromCode("PUBLIC_ASSET")).isEqualTo(OssPurposeEnum.PUBLIC_ASSET);
        assertThatThrownBy(() -> OssPurposeEnum.fromCode("public_asset"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OssPurposeEnum.fromCode(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ordinaryCreateAndMixedBatchCannotIntroduceBuiltinCodes() {
        DictRepository repository = mock(DictRepository.class);
        DictServiceImpl service = new DictServiceImpl(repository);
        DictSaveDTO builtin = new DictSaveDTO().setDataType("oss_purpose").setDataCode("OTHER");
        assertThatThrownBy(() -> service.save(builtin))
                .isInstanceOf(IllegalArgumentException.class);
        DictSaveDTO ordinary = new DictSaveDTO().setDataType("business_type").setDataCode("TEST");
        DictBatchSaveDTO batch =
                new DictBatchSaveDTO().setDictList(Arrays.asList(ordinary, builtin));
        assertThatThrownBy(() -> service.batchSave(batch))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void repositoryRejectsIdentityUpdateAndDeletionBeforeDatabaseWrite() {
        DictRepositoryImpl repository = spy(new DictRepositoryImpl());
        Dict original =
                new Dict()
                        .setId(1L)
                        .setDataType("oss_purpose")
                        .setDataCode("BUSINESS_ATTACHMENT")
                        .setDataValue("BUSINESS_ATTACHMENT");
        doReturn(original).when(repository).getById(1L);
        Dict replacement =
                new Dict()
                        .setId(1L)
                        .setDataType("oss_purpose")
                        .setDataCode("PUBLIC_ASSET")
                        .setDataValue("PUBLIC_ASSET");
        assertThatThrownBy(() -> repository.updateById(replacement))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.deleteById(1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.removeByDataType("oss_purpose"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repository.batchSave(Arrays.asList(original)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void presentationAndDisableCanChangeWithoutChangingRuntimeIdentity() {
        OssPurposeDictionaryPolicy.assertIdentityUnchanged(
                "oss_purpose",
                "BUSINESS_ATTACHMENT",
                "BUSINESS_ATTACHMENT",
                "oss_purpose",
                "BUSINESS_ATTACHMENT",
                "BUSINESS_ATTACHMENT");
        OssPurposeDictionaryPolicy.assertIdentityUnchanged(
                "oss_purpose", "BUSINESS_ATTACHMENT", "BUSINESS_ATTACHMENT", null, null, null);
        assertThatThrownBy(
                () ->
                        OssPurposeDictionaryPolicy.assertIdentityUnchanged(
                                "oss_purpose",
                                "BUSINESS_ATTACHMENT",
                                "BUSINESS_ATTACHMENT",
                                "oss_purpose",
                                null,
                                "PUBLIC_ASSET"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () ->
                        OssPurposeDictionaryPolicy.assertIdentityUnchanged(
                                "business",
                                "TEST",
                                "TEST",
                                "oss_purpose",
                                "BUSINESS_ATTACHMENT",
                                "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void categoryDeleteAndRenameCannotRemoveOrMoveBuiltinItems() {
        DictCategoryRepository categories = mock(DictCategoryRepository.class);
        DictRepository items = mock(DictRepository.class);
        DictCategoryServiceImpl service = new DictCategoryServiceImpl(categories, items);
        when(categories.getById(1L))
                .thenReturn(new DictCategory().setId(1L).setType("system").setCode("oss_purpose"));
        assertThatThrownBy(() -> service.deleteById(1L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () ->
                        service.updateById(
                                new DictCategoryUpdateDTO()
                                        .setId(1L)
                                        .setType("system")
                                        .setCode("renamed")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(categories, never()).removeById(any());
        verify(categories, never()).updateById(any(DictCategory.class));
        verifyNoInteractions(items);
    }
}
