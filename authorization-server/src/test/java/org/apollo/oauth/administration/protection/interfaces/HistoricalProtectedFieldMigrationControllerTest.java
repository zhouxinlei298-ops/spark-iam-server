package org.apollo.oauth.administration.protection.interfaces;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.web.annotation.ResponseResult;
import com.github.sparkzxl.web.support.ResponseResultAdvice;
import java.util.Collections;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationCycleResult;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationResult;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldManualCorrectionExportService;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldMigrationTrigger;
import org.apollo.oauth.administration.protection.interfaces.HistoricalProtectedFieldMigrationController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.HandlerInterceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 历史保护字段迁移Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class HistoricalProtectedFieldMigrationControllerTest {

    private HistoricalProtectedFieldMigrationTrigger trigger;
    private HistoricalProtectedFieldManualCorrectionExportService manualCorrectionExportService;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        trigger = mock(HistoricalProtectedFieldMigrationTrigger.class);
        manualCorrectionExportService = mock(HistoricalProtectedFieldManualCorrectionExportService.class);
        HistoricalProtectedFieldMigrationController controller = new HistoricalProtectedFieldMigrationController(trigger,
                manualCorrectionExportService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(ResponseResultAdvice.class)
                .addInterceptors(new HandlerInterceptor() {
                    @Override
                    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                        request.setAttribute(BaseContextConstants.RESPONSE_RESULT_ANN,
                                HistoricalProtectedFieldMigrationController.class.getAnnotation(ResponseResult.class));
                        return true;
                    }
                })
                .build();
    }

    @Test
    void executesManualMigrationCycleAndReturnsOnlySafeStatistics() throws Exception {
        HistoricalProtectedFieldMigrationCycleResult.FieldResult field =
                new HistoricalProtectedFieldMigrationCycleResult.FieldResult("ORGANIZATION",
                        "ORGANIZATION_CONTACT_PHONE", 1, 6, 2, 1, 3, 1, 1, 1, 0, true, false);
        HistoricalProtectedFieldMigrationResult result = HistoricalProtectedFieldMigrationResult.from(
                new HistoricalProtectedFieldMigrationCycleResult(true, Collections.singletonList(field)));
        when(trigger.executeOnce()).thenReturn(result);

        mockMvc.perform(post("/admin/protection/historical-migration/execute"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.status").value("PARTIAL"))
                .andExpect(jsonPath("$.result.lockAcquired").value(true))
                .andExpect(jsonPath("$.result.scanned").value(6))
                .andExpect(jsonPath("$.result.migrated").value(2))
                .andExpect(jsonPath("$.result.alreadyHandled").value(3))
                .andExpect(jsonPath("$.result.alreadyProtected").value(1))
                .andExpect(jsonPath("$.result.blankNormalized").value(1))
                .andExpect(jsonPath("$.result.noMigrationRequired").value(1))
                .andExpect(jsonPath("$.result.fieldResults[0].alreadyProtected").value(1))
                .andExpect(jsonPath("$.result.fieldResults[0].blankNormalized").value(1))
                .andExpect(jsonPath("$.result.fieldResults[0].noMigrationRequired").value(1))
                .andExpect(jsonPath("$.result.fieldResults[0].fieldCode").value("ORGANIZATION_CONTACT_PHONE"));

        verify(trigger).executeOnce();
        String body = objectMapper.writeValueAsString(result);
        assertThat(body).doesNotContain("cipher", "masked", "eqIdx", "physicalFieldCode", "fieldValue");
    }

    @Test
    void returnsSafeFailedResultWhenTriggerCannotStart() throws Exception {
        when(trigger.executeOnce()).thenReturn(HistoricalProtectedFieldMigrationResult.failed());

        mockMvc.perform(post("/admin/protection/historical-migration/execute"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.status").value("FAILED"))
                .andExpect(jsonPath("$.result.lockAcquired").value(false))
                .andExpect(jsonPath("$.result.fieldResults").isEmpty());
    }

    @Test
    void delegatesManualCorrectionDownloadWithoutWrappingXlsxResponse() throws Exception {
        mockMvc.perform(post("/admin/protection/historical-migration/manual-corrections/download"))
                .andExpect(status().isOk());

        verify(manualCorrectionExportService).exportPending(any(HttpServletResponse.class));
    }
}
