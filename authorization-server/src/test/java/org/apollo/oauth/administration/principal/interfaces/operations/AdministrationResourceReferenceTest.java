package org.apollo.oauth.administration.principal.interfaces.operations;

import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Collections;
import org.apollo.integration.admin.api.principal.user.result.UserResult;
import org.apollo.oauth.administration.principal.application.model.UserVO;
import org.apollo.oauth.administration.principal.application.service.UserService;
import org.apollo.oauth.administration.principal.infrastructure.entity.RBAC0Data;
import org.apollo.oauth.administration.principal.infrastructure.entity.RBACData;
import org.apollo.oauth.administration.shared.domain.model.bo.EnterpriseInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.OrganizationInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleInfo;
import org.apollo.oauth.administration.shared.domain.model.bo.StationInfo;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdministrationResourceReferenceTest {
    @Test
    void rbacReferencesContainIdentityAndDisplayButNeverAggregateExtras() throws Exception {
        JSONObject extra = new JSONObject();
        extra.put("sensitive", "not-in-membership");
        OrganizationInfo organization = new OrganizationInfo().setId(2L).setLabel("org").setCustomData(extra);
        EnterpriseInfo enterprise = new EnterpriseInfo().setId(3L).setEnterpriseName("enterprise").setLegalPersonPhone("not-in-membership");
        RoleInfo role = new RoleInfo().setId(4L).setStatus(true).setCode("reader").setName("Reader").setCustomData(extra);
        StationInfo station = new StationInfo().setId(5L).setStatus(true).setCode("station").setName("Station").setCustomData(extra);
        RBAC0Data membership = new RBAC0Data().setOrganization(organization).setEnterprise(enterprise)
                .setRoleList(Collections.singletonList(role)).setStationList(Collections.singletonList(station));
        UserVO user = new UserVO().setId(1L).setStatus(true).setRbacData(new RBACData().setRbacModel("RBAC0").setRbac0(membership));
        UserService service = mock(UserService.class);
        when(service.getById(1L)).thenReturn(user);
        UserResult result = new UserAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(org.apollo.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class)).getUserById(1L);
        assertEquals(2L, result.getRbacData().getRbac0().getOrganization().getId());
        assertEquals("reader", result.getRbacData().getRbac0().getRoleList().get(0).getCode());
        assertEquals(5L, result.getRbacData().getRbac0().getStationList().get(0).getId());
        String json = new ObjectMapper().writeValueAsString(result.getRbacData());
        assertFalse(json.contains("customData"));
        assertFalse(json.contains("legalPersonPhone"));
        assertFalse(json.contains("not-in-membership"));
        verify(service).getById(1L);
        verifyNoMoreInteractions(service);
    }
}
