package com.github.sparkzxl.oauth.administration.platform.interfaces.support;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldPurpose;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProtectedFieldRevealContractMapperTest {
    @Test
    void commandMappingPreservesEveryPurposeAndCopiesMutableCollections() {
        for (ProtectedFieldPurpose purpose : ProtectedFieldPurpose.values()) {
            ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
            command.setPurpose(purpose);
            command.setOwnerType("USER");
            command.setOwnerIds(new ArrayList<>(Arrays.asList(1L, 2L)));
            command.setFieldCodes(new ArrayList<>(Collections.singletonList("PHONE")));
            command.setReason("never-log-this-reason");
            command.setCorrelationId("correlation");
            com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand mapped =
                    ProtectedFieldRevealContractMapper.toApplication(command);
            assertEquals(purpose.name(), mapped.getPurpose().name());
            assertEquals(command.getOwnerType(), mapped.getOwnerType());
            assertEquals(command.getOwnerIds(), mapped.getOwnerIds());
            assertEquals(command.getFieldCodes(), mapped.getFieldCodes());
            assertEquals(command.getReason(), mapped.getReason());
            assertEquals(command.getCorrelationId(), mapped.getCorrelationId());
            command.getOwnerIds().clear();
            command.getFieldCodes().clear();
            assertEquals(2, mapped.getOwnerIds().size());
            assertEquals(1, mapped.getFieldCodes().size());
            assertFalse(mapped.toString().contains("never-log-this-reason"));
        }
    }

    @Test
    void allErrorCodesAndTransientValuesCrossBoundaryWithoutBecomingSuccess() {
        for (ProtectedFieldRevealErrorCode code : ProtectedFieldRevealErrorCode.values()) {
            ProtectedFieldRevealItemResult local = ProtectedFieldRevealItemResult.builder()
                    .ownerId(1L).fieldCode("PHONE").value("transient-value").errorCode(code).build();
            com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealItemResult result =
                    ProtectedFieldRevealContractMapper.toContract(local);
            assertEquals(code.name(), result.getErrorCode().name());
            assertEquals(local.getOwnerId(), result.getOwnerId());
            assertEquals(local.getFieldCode(), result.getFieldCode());
            assertEquals(local.getValue(), result.getValue());
            assertFalse(result.toString().contains("transient-value"));
            assertFalse(local.toString().contains("transient-value"));
        }
    }

    @Test
    void nullCommandAndNullItemRemainNull() {
        assertNull(ProtectedFieldRevealContractMapper.toApplication((ProtectedFieldRevealCommand) null));
        assertNull(ProtectedFieldRevealContractMapper.toContract((ProtectedFieldRevealItemResult) null));
    }
}
