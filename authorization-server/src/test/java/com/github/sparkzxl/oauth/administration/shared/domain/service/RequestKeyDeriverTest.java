package com.github.sparkzxl.oauth.administration.shared.domain.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 通用请求键派生器契约测试。 */
class RequestKeyDeriverTest {

    private static final String REQUEST_KEY = "6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11";

    @Test
    void derivesStableHexForSameCanonicalPurpose() {
        String first = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .scope("scope-a")
                .requestKey(REQUEST_KEY)
                .build(), 128);
        String second = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .scope("scope-a")
                .requestKey("  " + REQUEST_KEY + "  ")
                .build(), 128);

        assertThat(first).isEqualTo(second).matches("[0-9a-f]{32}");
    }

    @Test
    void derivesUnsignedDecimalWithinConfiguredBitLength() {
        String value = RequestKeyDeriver.unsignedDecimal(RequestKeyDeriver.derivation("example:create")
                .scope("scope-a")
                .requestKey(REQUEST_KEY)
                .build(), 64);

        assertThat(value).matches("[0-9]{1,20}");
        assertThat(Long.parseUnsignedLong(value)).isGreaterThanOrEqualTo(0L);
    }

    @Test
    void operationScopeAndBranchIsolateOutput() {
        RequestKeyDeriver.Derivation base = RequestKeyDeriver.derivation("example:create")
                .scope("scope-a")
                .branch("branch-a")
                .requestKey(REQUEST_KEY)
                .build();
        String otherOperation = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:other")
                .scope("scope-a")
                .branch("branch-a")
                .requestKey(REQUEST_KEY)
                .build(), 256);
        String otherScope = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .scope("scope-b")
                .branch("branch-a")
                .requestKey(REQUEST_KEY)
                .build(), 256);
        String otherBranch = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .scope("scope-a")
                .branch("branch-b")
                .requestKey(REQUEST_KEY)
                .build(), 256);

        String expected = RequestKeyDeriver.hex(base, 256);
        assertThat(otherOperation).isNotEqualTo(expected).hasSize(64);
        assertThat(otherScope).isNotEqualTo(expected);
        assertThat(otherBranch).isNotEqualTo(expected);
    }

    @Test
    void lengthPrefixSeparatesAmbiguousOperationAndScopeBoundaries() {
        String first = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .scope("scope:abc")
                .requestKey(REQUEST_KEY)
                .build(), 256);
        String second = RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create:scope")
                .scope("abc")
                .requestKey(REQUEST_KEY)
                .build(), 256);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void validatesRequestKeyOperationBranchAndBitLength() {
        assertThatThrownBy(() -> RequestKeyDeriver.normalize("short"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> RequestKeyDeriver.derivation("Bad Operation"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> RequestKeyDeriver.derivation("example:create")
                .branch("Bad Branch")
                .requestKey(REQUEST_KEY)
                .build())
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> RequestKeyDeriver.hex(RequestKeyDeriver.derivation("example:create")
                .requestKey(REQUEST_KEY)
                .build(), 12))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void supportsOptionalKeysAndCanonicalBranches() {
        assertThat(RequestKeyDeriver.normalizeOptional(null)).isNull();
        assertThat(RequestKeyDeriver.normalizeOptional(" ")).isNull();
        assertThat(RequestKeyDeriver.branchRequestKey(REQUEST_KEY, " PC ")).isEqualTo(REQUEST_KEY + ":pc");
        assertThatThrownBy(() -> RequestKeyDeriver.branchRequestKey(REQUEST_KEY, "bad branch"))
                .isInstanceOf(RuntimeException.class);
    }
}
