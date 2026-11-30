package com.github.sparkzxl.generator;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MybatisPlusGeneratorTest {

    @Test
    void moduleMapMatchesTheDisplayedBoundedContexts() {
        Map<String, String> moduleMap = MybatisPlusGenerator.getModuleMap();

        assertEquals("administration/organization", moduleMap.get("1"));
        assertEquals("administration/identity", moduleMap.get("2"));
        assertEquals("administration/access", moduleMap.get("3"));
        assertEquals("administration/application", moduleMap.get("4"));
        assertEquals("administration/platform", moduleMap.get("5"));
        assertEquals("administration/sociallogin", moduleMap.get("6"));
        assertEquals("administration/authentication", moduleMap.get("7"));
        assertEquals("iam/observability", moduleMap.get("8"));
        assertEquals("iam/protocol", moduleMap.get("9"));
        assertEquals("protection/audit", moduleMap.get("10"));
        assertEquals("protection/mode", moduleMap.get("11"));
        assertEquals("protection/projection", moduleMap.get("12"));
        assertEquals("protection/task", moduleMap.get("13"));
        assertEquals("administration/principal", moduleMap.get("14"));
        assertEquals(14, moduleMap.size());
    }
}
