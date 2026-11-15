package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.core.json.JsonUtils;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.application.convert.*;
import com.github.sparkzxl.oauth.administration.principal.domain.model.*;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.*;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserRoleRelationMapper;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class MembershipQueryAdapterTest {
    @Test
    void organizationMembersKeepOrderAndExistingDisplayFieldsWithoutCredentials() {
        UserRoleRelationMapper mapper = mock(UserRoleRelationMapper.class);
        User first = new User().setId(2L).setStatus(true).setUsername("member").setPassword("not-a-real-password");
        User second = new User().setId(1L).setStatus(false);
        when(mapper.userListBySocialCreditCodeList(Arrays.asList("a", "b"))).thenReturn(Arrays.asList(first, second));
        java.util.List<MemberSnapshot> result = new EnterpriseMemberQueryAdapter(mapper)
                .userListBySocialCreditCodeList(Arrays.asList("a", "b"));
        assertThat(result).extracting(MemberSnapshot::getId).containsExactly(2L, 1L);
        Object snapshotJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(MembershipSnapshotConvert.INSTANCE.users(result)), Object.class);
        Object voJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(UserConvert.INSTANCE.convertUserVoList(Arrays.asList(first, second))), Object.class);
        assertThat(snapshotJson).isEqualTo(voJson);
        first.setUsername("changed");
        assertThat(result.get(0).getUsername()).isEqualTo("member");
        assertThat(JsonUtils.getJson().toJson(result)).doesNotContain("password", "not-a-real-password");
        assertThatThrownBy(() -> result.clear()).isInstanceOf(UnsupportedOperationException.class);
        verify(mapper).userListBySocialCreditCodeList(Arrays.asList("a", "b"));
        verifyNoMoreInteractions(mapper);
    }



    @Test
    void enterpriseMembershipPreservesSqlAndDisplayMapping() {
        UserRoleRelationMapper mapper = mock(UserRoleRelationMapper.class);
        User user = new User().setId(9L).setStatus(true);
        when(mapper.userListBySocialCreditCodeList(Collections.singletonList("enterprise-a"))).thenReturn(Collections.singletonList(user));
        java.util.List<MemberSnapshot> result = new EnterpriseMemberQueryAdapter(mapper).userListBySocialCreditCodeList(Collections.singletonList("enterprise-a"));
        assertThat(result).extracting(MemberSnapshot::getId).containsExactly(9L);
        verify(mapper).userListBySocialCreditCodeList(Collections.singletonList("enterprise-a"));
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void rbacProjectionsKeepExistingPayloadAndDefensivelyCopyCustomData() {
        UserRoleRelationMapper mapper = mock(UserRoleRelationMapper.class);
        Map<String, Object> data = JsonUtils.getJson().toMap("{\"nested\":{\"value\":1}}");
        Role role = new Role().setId(3L).setStatus(true).setCustomData(data);
        Station station = new Station().setId(4L).setStatus(true);
        Enterprise enterprise = new Enterprise().setId(5L).setStatus(true);
        when(mapper.roleListByUserId(9L, 0L)).thenReturn(Collections.singletonList(role));
        when(mapper.stationListByUserId(9L, 0L)).thenReturn(Collections.singletonList(station));
        when(mapper.getEnterpriseByUserId(9L, 0L)).thenReturn(enterprise);
        RbacMembershipQueryAdapter query = new RbacMembershipQueryAdapter(mapper);
        RoleMembershipSnapshot roleSnapshot = query.roleListByUserId(9L, 0L).get(0);
        Object roleSnapshotJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(MembershipSnapshotConvert.INSTANCE.role(roleSnapshot)), Object.class);
        Object roleVoJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(RoleConvert.INSTANCE.convertRoleInfo(role)), Object.class);
        Object stationSnapshotJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(MembershipSnapshotConvert.INSTANCE.station(query.stationListByUserId(9L, 0L).get(0))), Object.class);
        Object stationVoJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(StationConvert.INSTANCE.convertStationInfo(station)), Object.class);
        Object enterpriseSnapshotJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(MembershipSnapshotConvert.INSTANCE.enterprise(query.getEnterpriseByUserId(9L, 0L))), Object.class);
        Object enterpriseVoJson = JsonUtils.getJson().toJavaObject(JsonUtils.getJson().toJson(EnterpriseConvert.INSTANCE.convertEnterpriseInfo(enterprise)), Object.class);
        assertThat(roleSnapshotJson).isEqualTo(roleVoJson);
        assertThat(stationSnapshotJson).isEqualTo(stationVoJson);
        assertThat(enterpriseSnapshotJson).isEqualTo(enterpriseVoJson);
        ((Map<String, Object>) data.get("nested")).put("value", 2);
        ((Map<String, Object>) roleSnapshot.getCustomData().get("nested")).put("value", 3);
        assertThat((Integer) ((Map<String, Object>) roleSnapshot.getCustomData().get("nested")).get("value")).isEqualTo(1);
        verify(mapper).roleListByUserId(9L, 0L);
        verify(mapper).stationListByUserId(9L, 0L);
        verify(mapper).getEnterpriseByUserId(9L, 0L);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void queryFailuresPropagateWithoutInventingMembership() {
        UserRoleRelationMapper mapper = mock(UserRoleRelationMapper.class);
        RuntimeException failure = new IllegalStateException("database unavailable");
        when(mapper.roleListByUserId(9L, 0L)).thenThrow(failure);
        assertThatThrownBy(() -> new RbacMembershipQueryAdapter(mapper).roleListByUserId(9L, 0L)).isSameAs(failure);
        when(mapper.userListBySocialCreditCodeList(Collections.singletonList("a"))).thenThrow(failure);
        assertThatThrownBy(() -> new EnterpriseMemberQueryAdapter(mapper).userListBySocialCreditCodeList(Collections.singletonList("a"))).isSameAs(failure);
    }
}
