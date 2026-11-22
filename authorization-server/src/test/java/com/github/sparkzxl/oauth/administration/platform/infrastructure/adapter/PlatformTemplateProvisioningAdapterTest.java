package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.TemplateFieldProvisioningCommand;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TemplateFieldRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TemplateField;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import java.util.Collection;

class PlatformTemplateProvisioningAdapterTest {
    private final TemplateRepository templates = mock(TemplateRepository.class);
    private final TemplateFieldRepository fields = mock(TemplateFieldRepository.class);
    private final PlatformTemplateProvisioningAdapter adapter =
            new PlatformTemplateProvisioningAdapter(templates, fields);

    @Test
    @SuppressWarnings("unchecked")
    void generatesFreshTemplateIdAndLinksFieldsByCode() {
        TemplateFieldProvisioningCommand field = new TemplateFieldProvisioningCommand()
                .setTemplateCode("organization").setFieldCode("name").setAllowNull(false);
        adapter.provision(Collections.singletonList(new TemplateProvisioningCommand()
                .setTemplateCode("organization").setTemplateId("seed-id").setVersion(1)),
                Collections.singletonList(field));
        ArgumentCaptor<Collection<com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Template>> templateCapture =
                ArgumentCaptor.forClass(Collection.class);
        verify(templates).saveBatch(templateCapture.capture());
        // 契约 templateId 只是部署级占位；新租户必须生成自己的模板 ID（001 演练 L-1）
        assertThat(templateCapture.getValue()).singleElement().satisfies(entity -> {
            assertThat(entity.getTemplateId()).isNotBlank().isNotEqualTo("seed-id").hasSize(32);
            assertThat(entity.getTemplateCode()).isEqualTo("organization");
            assertThat(entity.getVersion()).isEqualTo(1);
        });
        String generatedTemplateId = templateCapture.getValue().iterator().next().getTemplateId();
        ArgumentCaptor<Collection<TemplateField>> capture = ArgumentCaptor.forClass(Collection.class);
        verify(fields).saveBatch(capture.capture());
        assertThat(capture.getValue()).singleElement().satisfies(fieldEntity -> {
            assertThat(fieldEntity.getTemplateId()).isEqualTo(generatedTemplateId);
            assertThat(fieldEntity.getFieldCode()).isEqualTo("name");
            assertThat(fieldEntity.getAllowNull()).isFalse();
        });
        assertThat(field.getTemplateId()).isNull();
        org.mockito.InOrder order = inOrder(templates, fields);
        order.verify(templates).saveBatch(anyCollection());
        order.verify(fields).saveBatch(anyCollection());
    }

    @Test
    void persistenceFailurePropagatesWithoutWritingFields() {
        doThrow(new IllegalStateException("write failed")).when(templates).saveBatch(anyCollection());
        assertThatThrownBy(() -> adapter.provision(Collections.emptyList(), Collections.emptyList()))
                .isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(fields);
    }
}
