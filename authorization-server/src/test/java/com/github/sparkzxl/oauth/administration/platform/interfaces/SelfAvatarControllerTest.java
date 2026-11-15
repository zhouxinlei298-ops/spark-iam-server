package com.github.sparkzxl.oauth.administration.platform.interfaces;

import com.github.sparkzxl.oauth.administration.platform.application.model.FileUploadDTO;
import com.github.sparkzxl.oauth.administration.platform.application.service.FileOperateService;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * 自助AvatarController测试。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
class SelfAvatarControllerTest {
    private final FileOperateService files = mock(FileOperateService.class);
    private final SelfAvatarController controller = new SelfAvatarController(files);

    @Test
    void delegatesSingleAvatarUpload() {
        FileUploadDTO request = new FileUploadDTO();
        request.setFile(new MockMultipartFile("file", "avatar.png", "image/png", new byte[]{1}));
        when(files.uploadFile(
                org.mockito.ArgumentMatchers.any(
                        com.github.sparkzxl.oauth.administration.platform.application.model
                                .OssIncomingFile.class)))
                .thenReturn(new UploadFileModel());
        controller.upload(request);
        verify(files)
                .uploadFile(
                        org.mockito.ArgumentMatchers.argThat(
                                file ->
                                        file.getFileName()
                                                .equals(
                                                        request.getFile()
                                                                .getOriginalFilename())
                                                && file.getSize() == request.getFile().getSize()));
    }

    @Test
    void rejectsUnsupportedAndOversizeFilesBeforeStorage() {
        FileUploadDTO request = new FileUploadDTO();
        request.setFile(new MockMultipartFile("file", "avatar.html", "text/html", new byte[]{1}));
        assertThatThrownBy(() -> controller.upload(request)).isInstanceOf(RuntimeException.class);
        request.setFile(
                new MockMultipartFile(
                        "file", "avatar.png", "image/png", new byte[2 * 1024 * 1024 + 1]));
        assertThatThrownBy(() -> controller.upload(request)).isInstanceOf(RuntimeException.class);
        verifyNoInteractions(files);
    }
}
