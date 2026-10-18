package org.apollo.oauth.administration.principal.application.service.attribute;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.stereotype.Component;

/**
 * 扩展属性策略工厂
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Component
public class ExtendedAttributeHandlerFactory {

    private final Map<String, ExtendedAttributeHandler> handlerMap = new ConcurrentHashMap<>();

    /**
     * ExtendedAttributeHandlerFactory构造器。
     *
     * @param handlers 处理器参数
     */
    public ExtendedAttributeHandlerFactory(List<ExtendedAttributeHandler> handlers) {
        if (CollectionUtils.isNotEmpty(handlers)) {
            handlers.forEach(handler ->
                    handlerMap.put(handler.templateCode().toLowerCase(Locale.ROOT), handler)
            );
        }
    }

    /**
     * 获取处理器。
     *
     * @param templateCode 模板编码参数
     * @return 处理结果
     */
    public ExtendedAttributeHandler getHandler(String templateCode) {
        ExtendedAttributeHandler handler = handlerMap.get(templateCode.toLowerCase(Locale.ROOT));
        ArgumentAssert.notNull(handler, "不支持的模板类型: " + templateCode);
        return handler;
    }
}
