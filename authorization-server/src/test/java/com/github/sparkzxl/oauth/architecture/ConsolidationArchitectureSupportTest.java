package com.github.sparkzxl.oauth.architecture;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ConsolidationArchitectureSupportTest {
    @Test
    void detectsExplicitFqcnWildcardAndStaticReferences() {
        String type = "com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User";
        Set<String> known = new HashSet<>(Arrays.asList(type, "com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role"));
        assertEquals(Integer.valueOf(1), ConsolidationArchitectureSupport.references("import " + type + ";", known).get(type));
        assertEquals(Integer.valueOf(1), ConsolidationArchitectureSupport.references("new " + type + "();", known).get(type));
        assertEquals(Integer.valueOf(1), ConsolidationArchitectureSupport.references("import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.*; User user;", known).get(type));
        assertEquals(1, ConsolidationArchitectureSupport.references("import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.*; User user;", known).size());
        assertEquals(Integer.valueOf(1), ConsolidationArchitectureSupport.references("import static " + type + ".*;", known).get(type));
        assertEquals(Integer.valueOf(1), ConsolidationArchitectureSupport.references("import static " + type + ".CONSTANT;", known).get(type));
    }

    @Test
    void domainBoundaryCannotHideUnderLegacyPackages() {
        assertArrayEquals(new String[]{"administration", "principal", "application"},
                ConsolidationArchitectureSupport.boundary("com.github.sparkzxl.oauth.administration.principal.application.service.Example"));
        assertNull(ConsolidationArchitectureSupport.boundary("com.github.sparkzxl.oauth.administration.Example"));
    }
}
