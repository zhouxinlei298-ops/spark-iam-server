package com.github.sparkzxl.oauth.administration.oauth.interfaces;

import com.github.sparkzxl.log.annotation.OptLogRecord;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 资源目录写入端点的操作日志契约：写操作必须带 {@link OptLogRecord}，且不依赖审计事件。
 */
class ApplicationResourceCatalogControllerOptLogTest {

    @Test
    void mutatingEndpointsCarryOperationLogAnnotation() {
        for (String methodName : new String[]{"saveResource", "updateResourceStatus", "saveBinding",
                "removeBinding"}) {
            Method method = method(methodName);
            OptLogRecord annotation = method.getAnnotation(OptLogRecord.class);

            assertNotNull(annotation, methodName + " 必须声明 @OptLogRecord 操作日志");
            assertTrue(annotation.template() != null && annotation.template().contains("#{"),
                    methodName + " 的操作日志模板必须携带业务参数占位");
        }
    }

    @Test
    void readOnlyEndpointsDoNotEmitOperationLogs() {
        for (String methodName : new String[]{"protocolProfile", "resourcePage", "resourceList"}) {
            assertEquals(null, method(methodName).getAnnotation(OptLogRecord.class),
                    methodName + " 属只读查询，不写操作日志");
        }
    }

    private static Method method(String name) {
        for (Method candidate : ApplicationResourceCatalogController.class.getDeclaredMethods()) {
            if (candidate.getName().equals(name)) {
                return candidate;
            }
        }
        throw new AssertionError("method not found: " + name);
    }
}
