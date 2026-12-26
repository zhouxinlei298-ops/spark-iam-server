package com.github.sparkzxl.oauth.iam.telemetry.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.iam.core.oauth2.ExtensionOAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.observability.IamEventResult;
import com.github.sparkzxl.iam.core.observability.IamObservationDimension;
import com.github.sparkzxl.iam.core.observability.IamRuntimeEventType;
import com.github.sparkzxl.iam.flow.event.FlowEventType;
import com.github.sparkzxl.iam.server.event.AuthorizationServerEventType;
import com.github.sparkzxl.iam.server.grant.ExtensionAuthorizationGrantHandler;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.SparkExtensionOAuth2Grant;
import com.github.sparkzxl.oauth.administration.shared.contract.telemetry.AuthorizationServerEventStatsQuery;
import com.github.sparkzxl.oauth.iam.telemetry.application.convert.IamObservabilityEventConvert;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventDTO;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.IamObservabilityEventVO;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.IamObservabilityEventRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.IamObservabilityEvent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;

/**
 * <p>
 * IAM 统一可观测性事件只读查询服务
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-10 12:15:00
 */
@Service
@RequiredArgsConstructor
public class IamObservabilityEventServiceImpl implements IamObservabilityEventService, AuthorizationServerEventStatsQuery {

    private final IamObservabilityEventRepository iamObservabilityEventRepository;
    private final ObjectProvider<ExtensionAuthorizationGrantHandler> extensionGrantFlows;

    /**
     * 分页查询审计事件。
     *
     * @param page  分页参数
     * @param query 查询条件
     * @return 审计事件分页结果
     */
    @Override
    public Page<IamObservabilityEventVO> page(Page<IamObservabilityEvent> page, IamObservabilityEventDTO query) {
        IamObservabilityEvent filter = IamObservabilityEventConvert.INSTANCE.convertIamObservabilityEvent(query);
        // 事件表按 (occurred_at, id) 倒序，保证翻页结果稳定且不重不漏
        LambdaQueryWrapper<IamObservabilityEvent> wrapper = new LambdaQueryWrapper<>(filter)
                .orderByDesc(IamObservabilityEvent::getOccurredAt)
                .orderByDesc(IamObservabilityEvent::getId);
        Page<IamObservabilityEvent> records = iamObservabilityEventRepository.page(page, wrapper);
        Page<IamObservabilityEventVO> result = IamObservabilityEventConvert.INSTANCE.convertIamObservabilityEventVoPage(records);
        result.getRecords().forEach(this::fillDisplayNames);
        return result;
    }

    /**
     * 按标识查询审计事件详情。
     *
     * @param id 审计事件标识
     * @return 审计事件详情，不存在时返回 null
     */
    @Override
    public IamObservabilityEventVO getById(Long id) {
        IamObservabilityEventVO result = IamObservabilityEventConvert.INSTANCE.convertIamObservabilityEventVo(
                iamObservabilityEventRepository.getById(id));
        fillDisplayNames(result);
        return result;
    }

    private void fillDisplayNames(IamObservabilityEventVO event) {
        if (event == null) {
            return;
        }
        event.setDimensionName(IamObservationDimension.displayNameOf(event.getDimension()));
        event.setEventTypeName(eventTypeDisplayName(event.getDimension(), event.getEventType()));
        event.setResultName(IamEventResult.displayNameOf(event.getResult()));
        event.setGrantTypeName(grantTypeDisplayName(event.getGrantType()));
    }

    private String eventTypeDisplayName(String dimension, String eventType) {
        if (StringUtils.isBlank(eventType)) {
            return eventType;
        }
        if (IamObservationDimension.AUTHORIZATION_SERVER.name().equals(dimension)) {
            try {
                return AuthorizationServerEventType.valueOf(eventType).displayName();
            } catch (IllegalArgumentException ignored) {
                return eventType;
            }
        }
        if (IamObservationDimension.FLOW.name().equals(dimension)) {
            try {
                return FlowEventType.valueOf(eventType).displayName();
            } catch (IllegalArgumentException ignored) {
                return eventType;
            }
        }
        return IamRuntimeEventType.displayNameOf(eventType);
    }

    private String grantTypeDisplayName(String grantType) {
        if (StringUtils.isBlank(grantType)) {
            return grantType;
        }
        String standardName = OAuth2Grant.displayNameOf(grantType);
        if (!grantType.equals(standardName)) {
            return standardName;
        }
        String extensionName = ExtensionOAuth2Grant.displayNameOf(grantType);
        if (!grantType.equals(extensionName)) {
            return extensionName;
        }
        String sparkoExtensionName = SparkExtensionOAuth2Grant.displayNameOf(grantType);
        if (!grantType.equals(sparkoExtensionName)) {
            return sparkoExtensionName;
        }
        return extensionGrantFlows.orderedStream()
                .map(ExtensionAuthorizationGrantHandler::descriptor)
                .filter(descriptor -> descriptor != null && grantType.equals(descriptor.grantType().value()))
                .map(descriptor -> StringUtils.defaultIfBlank(descriptor.displayName(), grantType))
                .findFirst()
                .orElse(grantType);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<AuthorizationServerEventType, Long> countSince(LocalDateTime since) {
        ArgumentAssert.notNull(since, "起始时间不能为空");
        // 只取事件类型一列并在内存中计数：时间段内事件量有限，也避免分组列别名在不同数据库间的大小写差异
        Map<AuthorizationServerEventType, Long> counts = new EnumMap<>(AuthorizationServerEventType.class);
        for (IamObservabilityEvent event : iamObservabilityEventRepository.list(new LambdaQueryWrapper<IamObservabilityEvent>()
                .select(IamObservabilityEvent::getEventType)
                .eq(IamObservabilityEvent::getDimension, IamObservationDimension.AUTHORIZATION_SERVER.name())
                .ge(IamObservabilityEvent::getOccurredAt, since))) {
            AuthorizationServerEventType eventType = parseAuthorizationServerEventType(event.getEventType());
            if (eventType != null) {
                counts.merge(eventType, 1L, Long::sum);
            }
        }
        return counts;
    }

    /**
     * 解析授权服务器事件类型。
     *
     * @param eventType 事件类型存储值
     * @return 对应的枚举；空值或未知类型（例如框架升级新增而本服务未同步）返回 {@code null}
     */
    private AuthorizationServerEventType parseAuthorizationServerEventType(String eventType) {
        if (StringUtils.isBlank(eventType)) {
            return null;
        }
        for (AuthorizationServerEventType candidate : AuthorizationServerEventType.values()) {
            if (candidate.name().equals(eventType)) {
                return candidate;
            }
        }
        return null;
    }
}
