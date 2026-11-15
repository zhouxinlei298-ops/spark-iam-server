package com.github.sparkzxl.oauth.iam.telemetry.interfaces;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.IamObservabilityEventService;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * IamObservability事件Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class IamObservabilityEventControllerTest {

    @Test
    void exposesOnlyBoundedReadEndpoints() {
        Set<String> endpointNames = new HashSet<String>();
        for (Method method : IamObservabilityEventController.class.getDeclaredMethods()) {
            if (isHttpEndpoint(method)) {
                endpointNames.add(method.getName());
            }
        }

        Set<String> expected = new HashSet<String>(Arrays.asList(
                "iamObservabilityEventPage", "getIamObservabilityEventById"));
        assertEquals(expected, endpointNames);
        assertFalse(endpointNames.contains("iamObservabilityEventList"));
        assertFalse(endpointNames.contains("saveIamObservabilityEvent"));
        assertFalse(endpointNames.contains("updateIamObservabilityEvent"));
        assertFalse(endpointNames.contains("deleteById"));
    }

    @Test
    void rejectsUnboundedPageRequestsBeforeQueryingAuditRecords() {
        IamObservabilityEventService service = mock(IamObservabilityEventService.class);
        IamObservabilityEventController controller = new IamObservabilityEventController(service);

        assertThrows(IllegalArgumentException.class,
                () -> controller.iamObservabilityEventPage(1, 101, new IamObservabilityEventDTO()));
        assertThrows(IllegalArgumentException.class,
                () -> controller.iamObservabilityEventPage(0, 15, new IamObservabilityEventDTO()));
        verifyNoInteractions(service);
    }

    private static boolean isHttpEndpoint(Method method) {
        return method.isAnnotationPresent(GetMapping.class)
                || method.isAnnotationPresent(PostMapping.class)
                || method.isAnnotationPresent(PutMapping.class)
                || method.isAnnotationPresent(DeleteMapping.class);
    }
}
