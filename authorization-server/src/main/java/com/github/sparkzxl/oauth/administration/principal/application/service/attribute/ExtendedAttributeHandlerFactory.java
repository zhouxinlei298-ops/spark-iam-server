package com.github.sparkzxl.oauth.administration.principal.application.service.attribute;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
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
     * <p>处理器编码必须落在 {@link AttributeSubjectType} 枚举内，启动期发现漂移直接失败，
     * 避免出现模板可配置但属性无处存储的类型。</p>
     *
     * @param handlers 处理器参数
     */
    public ExtendedAttributeHandlerFactory(List<ExtendedAttributeHandler> handlers) {
        if (CollectionUtils.isNotEmpty(handlers)) {
            handlers.forEach(handler -> {
                String templateCode = handler.templateCode().toLowerCase(Locale.ROOT);
                ArgumentAssert.isTrue(AttributeSubjectType.fromCode(templateCode) != null,
                        "扩展属性处理器「" + handler.templateCode() + "」不属于主体类型枚举，请核对 AttributeSubjectType");
                handlerMap.put(templateCode, handler);
            });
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
