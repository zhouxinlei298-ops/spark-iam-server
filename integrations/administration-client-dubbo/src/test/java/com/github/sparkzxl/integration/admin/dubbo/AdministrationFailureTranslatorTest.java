package com.github.sparkzxl.integration.admin.dubbo;

import com.github.sparkzxl.dubbo.support.RpcCaptureException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationErrorCode;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.error.AdministrationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Dubbo 消费侧失败翻译器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
class AdministrationFailureTranslatorTest {

    @Test
    void translatesErrorCodeIntoItsOwnContractException() {
        RuntimeException failure =
                new RpcCaptureException("spark-iam-server", AdministrationErrorCode.FORBIDDEN.code(), "forbidden");

        RuntimeException translated = AdministrationFailureTranslator.translate(failure);

        assertEquals(ForbiddenException.class, translated.getClass());
        assertEquals(AdministrationErrorCode.FORBIDDEN.code(),
                ((AdministrationException) translated).errorCode());
        assertSame(failure, translated.getCause());
    }

    @Test
    void everyContractErrorCodeIsRecognisedAndOnlyUnknownCategoriesFallBack() {
        for (AdministrationErrorCode code : AdministrationErrorCode.values()) {
            RuntimeException failure = new RpcCaptureException("spark-iam-server", code.code(), "boom");
            RuntimeException translated = AdministrationFailureTranslator.translate(failure);

            org.junit.jupiter.api.Assertions.assertTrue(translated instanceof AdministrationException,
                    "contract error code " + code + " must resolve to a contract exception");
            if (code == AdministrationErrorCode.SERVER_ERROR || code == AdministrationErrorCode.CLIENT) {
                assertEquals(AdministrationException.class, translated.getClass(),
                        code + " has no dedicated exception and must fall back to AdministrationException");
            } else {
                assertEquals(code.code(), ((AdministrationException) translated).errorCode(),
                        code + " must keep its own error code, not fall back");
            }
        }
    }

    @Test
    void leavesNonContractFailureUntouched() {
        IllegalStateException failure = new IllegalStateException("boom");

        assertSame(failure, AdministrationFailureTranslator.translate(failure));
    }

    @Test
    void leavesFrameworkFailureWithoutContractCodeUntouched() {
        RpcCaptureException failure = new RpcCaptureException("other-service", "C0110", "rpc failed");

        assertSame(failure, AdministrationFailureTranslator.translate(failure));
        assertNull(AdministrationFailureTranslator.resolveErrorCode(failure));
    }
}
