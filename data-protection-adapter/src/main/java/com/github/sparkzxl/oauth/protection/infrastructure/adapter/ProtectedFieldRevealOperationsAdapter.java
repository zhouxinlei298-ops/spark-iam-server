package com.github.sparkzxl.oauth.protection.infrastructure.adapter;

import com.github.sparkzxl.core.base.result.R;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedProjectionView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealRequest;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealOperations;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldValueRepository;
import com.github.sparkzxl.protection.api.model.BatchTransformCommand;
import com.github.sparkzxl.protection.api.model.BatchTransformItem;
import com.github.sparkzxl.protection.api.model.BatchTransformResult;
import com.github.sparkzxl.protection.api.model.BatchTransformResultItem;
import com.github.sparkzxl.protection.sdk.DataProtectionClient;
import org.springframework.stereotype.Component;

/**
 * 明文揭示端口适配器。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedFieldRevealOperationsAdapter implements ProtectedFieldRevealOperations {

    private final ProtectedFieldValueRepository projectionRepository;
    private final DataProtectionClient dataProtectionClient;

    public ProtectedFieldRevealOperationsAdapter(ProtectedFieldValueRepository projectionRepository,
                                                 DataProtectionClient dataProtectionClient) {
        this.projectionRepository = projectionRepository;
        this.dataProtectionClient = dataProtectionClient;
    }

    @Override
    public List<ProtectedProjectionView> listProjections(String tenantId, String ownerType, Collection<Long> ownerIds) {
        return projectionRepository.list(tenantId, ownerType, ownerIds).stream()
                .map(value -> new ProtectedProjectionView(value.getOwnerId(), value.getFieldCode(),
                        value.getMaskedValue(), value.getEqIdx()))
                .collect(Collectors.toList());
    }

    @Override
    public List<ProtectedRevealItemOutcome> decrypt(ProtectedRevealRequest request) {
        List<BatchTransformItem> items = new ArrayList<>();
        for (ProtectedRevealItemCommand command : request.getItems()) {
            items.add(BatchTransformItem.builder().recordId(command.getRecordId()).value(command.getCiphertext())
                    .idempotencyKey(command.getIdempotencyKey()).build());
        }
        BatchTransformCommand command = BatchTransformCommand.builder().applicationId(request.getApplicationId())
                .entityName(request.getEntityName()).fieldName(request.getFieldName()).purpose(request.getPurpose())
                .reason(request.getReason()).outputMode(request.getOutputMode()).items(items).build();
        R<BatchTransformResult> response = dataProtectionClient.batchTransform(command);
        if (response == null || !response.isSuccess() || response.getResult() == null) {
            throw new IllegalStateException("data protection rejected the reveal request");
        }
        BatchTransformResult result = response.getResult();
        if (result == null || result.getItems() == null) {
            throw new IllegalStateException("empty data protection response");
        }
        return result.getItems().stream().map(this::toOutcome).collect(Collectors.toList());
    }

    private ProtectedRevealItemOutcome toOutcome(BatchTransformResultItem item) {
        return new ProtectedRevealItemOutcome(item.getRecordId(), Boolean.TRUE.equals(item.isSuccess()),
                item.getPlaintext(), item.getErrorCode());
    }
}
