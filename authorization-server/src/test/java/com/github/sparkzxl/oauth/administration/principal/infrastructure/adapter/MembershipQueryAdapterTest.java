package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import java.util.Arrays;
import java.util.Collections;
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
        assertThat(JSON.parse(JSON.toJSONString(MembershipSnapshotConvert.INSTANCE.users(result))))
                .isEqualTo(JSON.parse(JSON.toJSONString(UserConvert.INSTANCE.convertUserVoList(Arrays.asList(first, second)))));
        first.setUsername("changed");
        assertThat(result.get(0).getUsername()).isEqualTo("member");
        assertThat(JSON.toJSONString(result)).doesNotContain("password", "not-a-real-password");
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
        JSONObject data = JSON.parseObject("{\"nested\":{\"value\":1}}");
        Role role = new Role().setId(3L).setStatus(true).setCustomData(data);
        Station station = new Station().setId(4L).setStatus(true);
        Enterprise enterprise = new Enterprise().setId(5L).setStatus(true);
        when(mapper.roleListByUserId(9L, 0L)).thenReturn(Collections.singletonList(role));
        when(mapper.stationListByUserId(9L, 0L)).thenReturn(Collections.singletonList(station));
        when(mapper.getEnterpriseByUserId(9L, 0L)).thenReturn(enterprise);
        RbacMembershipQueryAdapter query = new RbacMembershipQueryAdapter(mapper);
        RoleMembershipSnapshot roleSnapshot = query.roleListByUserId(9L, 0L).get(0);
        assertThat(JSON.parse(JSON.toJSONString(MembershipSnapshotConvert.INSTANCE.role(roleSnapshot))))
                .isEqualTo(JSON.parse(JSON.toJSONString(RoleConvert.INSTANCE.convertRoleInfo(role))));
        assertThat(JSON.parse(JSON.toJSONString(MembershipSnapshotConvert.INSTANCE.station(query.stationListByUserId(9L, 0L).get(0)))))
                .isEqualTo(JSON.parse(JSON.toJSONString(StationConvert.INSTANCE.convertStationInfo(station))));
        assertThat(JSON.parse(JSON.toJSONString(MembershipSnapshotConvert.INSTANCE.enterprise(query.getEnterpriseByUserId(9L, 0L)))))
                .isEqualTo(JSON.parse(JSON.toJSONString(EnterpriseConvert.INSTANCE.convertEnterpriseInfo(enterprise))));
        data.getJSONObject("nested").put("value", 2);
        roleSnapshot.getCustomData().getJSONObject("nested").put("value", 3);
        assertThat(roleSnapshot.getCustomData().getJSONObject("nested").getInteger("value")).isEqualTo(1);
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
