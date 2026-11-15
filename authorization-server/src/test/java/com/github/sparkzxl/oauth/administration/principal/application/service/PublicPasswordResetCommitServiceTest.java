package com.github.sparkzxl.oauth.administration.principal.application.service;

import java.util.UUID;
import java.util.function.LongFunction;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationOutbox;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicRecoveryPasswordWriter;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 应用用例只编排端口，固定渠道、版本和已提交结果的重试语义。 */
class PublicPasswordResetCommitServiceTest {
    private final PublicAccountOperationJournal operations = mock(PublicAccountOperationJournal.class);
    private final PublicRecoveryPasswordWriter passwords = mock(PublicRecoveryPasswordWriter.class);
    private final PublicPasswordResetRevocationOutbox revocations = mock(PublicPasswordResetRevocationOutbox.class);
    private final PublicPasswordResetCommitService service = new PublicPasswordResetCommitService(operations, passwords, revocations);

    @Test
    void fixedPasswordWritePrecedesIntentAndUsesCommittedNextVersion() {
        PublicAccountOperationCommand command = command();
        executeMutation(command);
        when(passwords.update("tenant-a", 7L, 3, "stored-email", "encoded-test-value")).thenReturn(52L);
        PublicAccountOperationResult result = service.commit(command, 7L, 3, "stored-email", "encoded-test-value");
        assertThat(result.getResultCode()).isEqualTo("PASSWORD_RESET");
        assertThat(result.getSubjectId()).isEqualTo(7L);
        InOrder order = inOrder(passwords, revocations);
        order.verify(passwords).update("tenant-a", 7L, 3, "stored-email", "encoded-test-value");
        order.verify(revocations).append("tenant-a", command.getFlowId(), 7L, 4, 52L);
        verifyNoMoreInteractions(passwords, revocations);
    }

    @Test
    void rejectedConditionalWriteAbortsBeforeIntent() {
        PublicAccountOperationCommand command = command();
        executeMutation(command);
        assertThatThrownBy(() -> service.commit(command, 7L, 3, "stored-email", "encoded-test-value"))
                .isInstanceOf(IllegalStateException.class);
        verify(passwords).update("tenant-a", 7L, 3, "stored-email", "encoded-test-value");
        verifyNoInteractions(revocations);
    }

    @Test
    void completedRetryRestoresOriginalResultWithoutWritingAgain() {
        PublicAccountOperationCommand command = command();
        PublicAccountOperationResult committed = new PublicAccountOperationResult("PASSWORD_RESET", 7L);
        when(operations.execute(eq(command), any())).thenReturn(committed);
        assertThat(service.commit(command, 7L, 3, "stored-email", "encoded-test-value")).isSameAs(committed);
        verifyNoInteractions(passwords, revocations);
    }

    @Test
    void versionOverflowIsRejectedBeforeReservingOrWriting() {
        assertThatThrownBy(() -> service.commit(command(), 7L, Integer.MAX_VALUE, "stored-email", "encoded-test-value"))
                .isInstanceOf(ArithmeticException.class);
        verifyNoInteractions(operations, passwords, revocations);
    }

    private void executeMutation(PublicAccountOperationCommand command) {
        when(operations.execute(eq(command), any())).thenAnswer(call ->
                call.<LongFunction<PublicAccountOperationResult>>getArgument(1).apply(1L));
    }

    private PublicAccountOperationCommand command() {
        return new PublicAccountOperationCommand("tenant-a", "password-reset", UUID.randomUUID().toString(),
                PublicAccountRequestVerifier.VERSION, new byte[32], new byte[32], System.currentTimeMillis() + 120000L);
    }
}
