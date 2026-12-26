package com.github.sparkzxl.oauth.iam.authorization.infrastructure.introspection;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.client.RegisteredClientRepository;
import com.github.sparkzxl.iam.server.revocation.TokenIntrospectionScopeContext;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileType;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SparkTenantIntrospectionScopePolicyTest {
    private static final String CALLER="apollo-iam-introspection";
    private static final String TARGET="AP20261021101";
    private final Map<String, RegisteredClient> clients=new HashMap<>();
    private final Map<String, ApplicationProtocolProfileSnapshot> profiles=new HashMap<>();
    private SparkIntrospectionScopeProperties properties;
    @BeforeEach void setUp(){
        clients.put(CALLER, RegisteredClient.builder(CALLER).attributes(Collections.singletonMap("tenant_id","t1")).build());
        clients.put(TARGET, RegisteredClient.builder(TARGET).attributes(Collections.singletonMap("tenant_id","t2")).build());
        properties=new SparkIntrospectionScopeProperties(); properties.setEnabled(true);
        profiles.put(CALLER, snapshot(CALLER,true,false)); profiles.put(TARGET,snapshot(TARGET,false,false));
    }
    @Test void callerFlagAndTargetFlagDriveCrossClientDecision(){
        assertFalse(policy().allows(CALLER,TARGET));
        profiles.put(TARGET,snapshot(TARGET,false,true));
        assertTrue(policy().allows(CALLER,TARGET));
    }
    @Test void sameClientStillAllowedWithoutProfile(){
        assertTrue(policy().allows("unknown","unknown"));
    }
    @Test void missingOrDisabledProfileFailsClosedForCaller(){
        profiles.remove(CALLER); assertFalse(policy().allows(CALLER,TARGET));
    }
    @Test void missingTargetProfileFailsClosed(){
        profiles.remove(TARGET);
        assertFalse(policy().allows(CALLER,TARGET));
    }
    @Test void targetNotExposableIsRejectedEvenSameTenant(){
        clients.put(TARGET, RegisteredClient.builder(TARGET).attributes(Collections.singletonMap("tenant_id","t1")).build());
        assertFalse(policy().allows(CALLER,TARGET));
    }
    @Test void rateLimiterFailureRemainsDenied(){
        SparkTenantIntrospectionScopePolicy p=new SparkTenantIntrospectionScopePolicy(repo(),properties,id->false,new SparkIntrospectionAuditRecorder(null),query());
        assertFalse(p.allows(CALLER,TARGET));
    }
    @Test void audienceMatchOnlyRunsWhenTargetNotExposable(){
        properties.setCallerAudienceMatch(true);
        ApplicationProtocolProfileSnapshot caller=snapshot(CALLER,true,true);
        profiles.put(CALLER,caller);
        assertFalse(policy().allows(context(CALLER,TARGET,"https://api.example.com/orders")));
        profiles.put(CALLER,new ApplicationProtocolProfileSnapshot(CALLER,"t1",ApplicationProtocolProfileType.APOLLO_PROJECTED,1L,Collections.singletonList(new com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot("https://api.example.com/orders",null,1L)),true,false));
        assertTrue(policy().allows(context(CALLER,TARGET,"https://api.example.com/orders")));
    }
    private TokenIntrospectionScopeContext context(String c,String t,String r){return new TokenIntrospectionScopeContext(c,t,r,Collections.emptySet());}
    private SparkTenantIntrospectionScopePolicy policy(){return new SparkTenantIntrospectionScopePolicy(repo(),properties,id->true,new SparkIntrospectionAuditRecorder(null),query());}
    private RegisteredClientRepository repo(){return id->clients.get(id);}
    private ApplicationProtocolProfileQuery query(){return id -> Optional.ofNullable(profiles.get(id));}
    private ApplicationProtocolProfileSnapshot snapshot(String id,boolean trusted,boolean exposable){return new ApplicationProtocolProfileSnapshot(id,"t1",ApplicationProtocolProfileType.APOLLO_PROJECTED,1L,Collections.emptyList(),trusted,exposable);}
}
