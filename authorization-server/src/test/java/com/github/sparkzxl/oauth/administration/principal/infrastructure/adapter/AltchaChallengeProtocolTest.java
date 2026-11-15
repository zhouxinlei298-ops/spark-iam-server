package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ALTCHA v2 自实现协议的签发与校验向量；覆盖篡改、过期、绑定与求解边界。 */
class AltchaChallengeProtocolTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef-0123456789";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final MutableClock clock = new MutableClock(Instant.parse("2026-10-23T08:00:00Z"));
    private final AltchaChallengeProtocol protocol = new AltchaChallengeProtocol(
            clock, SECRET.getBytes(StandardCharsets.UTF_8), 2000L, 120L, MAPPER);

    /**
     * 以测试内暴力求解模拟浏览器 PoW，返回 Base64 应答
     */
    private String solve(String challengeJson) throws Exception {
        JsonNode node = MAPPER.readTree(challengeJson);
        String salt = node.get("salt").asText();
        String target = node.get("challenge").asText();
        long max = node.get("maxnumber").asLong();
        for (long number = 0; number <= max; number++) {
            if (target.equals(sha256Hex(salt + ":" + number))) {
                ((ObjectNode) node).put("number", number);
                return Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        throw new AssertionError("challenge not solvable within maxnumber");
    }

    private String issued() {
        return protocol.issue("master", "registration", "flow-1", "SEND_CODE");
    }

    @Test
    void issueAndVerifyRoundTripVerifies() throws Exception {
        AltchaChallengeProtocol.Result result = protocol.verify(solve(issued()),
                "master", "registration", "flow-1", "SEND_CODE");
        assertEquals(AltchaChallengeProtocol.Outcome.VERIFIED, result.outcome);
        assertNotNull(result.challengeHex);
        assertEquals(64, result.challengeHex.length());
    }

    @Test
    void protocolRemainsStatelessAcrossInstances() throws Exception {
        AltchaChallengeProtocol second = new AltchaChallengeProtocol(
                clock, SECRET.getBytes(StandardCharsets.UTF_8), 2000L, 120L, MAPPER);
        assertEquals(AltchaChallengeProtocol.Outcome.VERIFIED,
                second.verify(solve(issued()), "master", "registration", "flow-1", "SEND_CODE").outcome);
    }

    @Test
    void tamperedChallengeFieldBreaksSignature() throws Exception {
        JsonNode node = MAPPER.readTree(issued());
        ((ObjectNode) node).put("challenge", "ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff");
        String payload = Base64.getEncoder().encodeToString(
                MAPPER.writeValueAsBytes(addSolution(node, 1L)));
        assertEquals(AltchaChallengeProtocol.Outcome.BAD_SIGNATURE,
                protocol.verify(payload, "master", "registration", "flow-1", "SEND_CODE").outcome);
    }

    @Test
    void authoritativeBindingMismatchRejected() throws Exception {
        assertEquals(AltchaChallengeProtocol.Outcome.BINDING_MISMATCH,
                protocol.verify(solve(issued()), "master", "registration", "flow-2", "SEND_CODE").outcome);
        assertEquals(AltchaChallengeProtocol.Outcome.BINDING_MISMATCH,
                protocol.verify(solve(issued()), "master", "password-reset", "flow-1", "SEND_CODE").outcome);
    }

    @Test
    void expiredChallengeRejected() throws Exception {
        String payload = solve(issued());
        clock.advanceSeconds(120L);
        assertEquals(AltchaChallengeProtocol.Outcome.EXPIRED,
                protocol.verify(payload, "master", "registration", "flow-1", "SEND_CODE").outcome);
    }

    @Test
    void wrongSolutionRejected() throws Exception {
        JsonNode node = MAPPER.readTree(issued());
        String salt = node.get("salt").asText();
        long wrong = 1999L;
        while ((node.get("challenge").asText()).equals(sha256Hex(salt + ":" + wrong))) {
            wrong--;
        }
        String payload = Base64.getEncoder().encodeToString(
                MAPPER.writeValueAsBytes(addSolution(node, wrong)));
        assertEquals(AltchaChallengeProtocol.Outcome.WRONG_SOLUTION,
                protocol.verify(payload, "master", "registration", "flow-1", "SEND_CODE").outcome);

        String missing = Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8));
        assertEquals(AltchaChallengeProtocol.Outcome.WRONG_SOLUTION,
                protocol.verify(missing, "master", "registration", "flow-1", "SEND_CODE").outcome);
    }

    @Test
    void malformedPayloadsRejected() {
        assertEquals(AltchaChallengeProtocol.Outcome.MALFORMED, protocol.verify(null, "m", "r", "f", "a").outcome);
        assertEquals(AltchaChallengeProtocol.Outcome.MALFORMED, protocol.verify("", "m", "r", "f", "a").outcome);
        assertEquals(AltchaChallengeProtocol.Outcome.MALFORMED,
                protocol.verify("!not-base64!", "m", "r", "f", "a").outcome);
        assertEquals(AltchaChallengeProtocol.Outcome.MALFORMED,
                protocol.verify(Base64.getEncoder().encodeToString("{}".getBytes(StandardCharsets.UTF_8)),
                        "m", "r", "f", "a").outcome);
        JsonNode node = MAPPER.createObjectNode();
        ((ObjectNode) node).put("algorithm", "MD5");
        assertEquals(AltchaChallengeProtocol.Outcome.MALFORMED,
                protocol.verify(Base64.getEncoder().encodeToString(node.toString().getBytes(StandardCharsets.UTF_8)),
                        "m", "r", "f", "a").outcome);
    }

    @Test
    void invalidConstructionRejected() {
        assertThrows(IllegalArgumentException.class, () -> new AltchaChallengeProtocol(
                clock, "short".getBytes(StandardCharsets.UTF_8), 100L, 120L, MAPPER));
        assertThrows(IllegalArgumentException.class, () -> new AltchaChallengeProtocol(
                clock, SECRET.getBytes(StandardCharsets.UTF_8), 0L, 120L, MAPPER));
        assertThrows(IllegalArgumentException.class, () -> new AltchaChallengeProtocol(
                clock, SECRET.getBytes(StandardCharsets.UTF_8), 2_000_000_000L, 120L, MAPPER));
        assertThrows(IllegalArgumentException.class, () -> new AltchaChallengeProtocol(
                clock, SECRET.getBytes(StandardCharsets.UTF_8), 100L, 0L, MAPPER));
    }

    @Test
    void issuedChallengesAreUniqueAndBound() throws Exception {
        JsonNode first = MAPPER.readTree(issued());
        JsonNode second = MAPPER.readTree(issued());
        assertTrue(!first.get("salt").asText().equals(second.get("salt").asText()));
        assertEquals("master", first.path("binding").path("tenant").asText());
        assertEquals("registration", first.path("binding").path("purpose").asText());
        assertEquals("flow-1", first.path("binding").path("flowId").asText());
        assertEquals("SEND_CODE", first.path("binding").path("action").asText());
        assertEquals(2000L, first.get("maxnumber").asLong());
        assertNull(first.get("number"));
    }

    @Test
    void serverSideIssueAndVerifyLatencyStaysWithinBudget() throws Exception {
        // 求解一次后重复校验同一应答：协议无状态，重复 verify 不消耗任何一次性资源。
        String solved = solve(issued());
        long issueStart = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            protocol.issue("master", "registration", "flow-bench-" + i, "SEND_CODE");
        }
        long issueMicros = (System.nanoTime() - issueStart) / 200L / 1_000L;
        System.out.println("[ALTCHA-BENCH] issue mean=" + issueMicros + "us over 200 calls");
        long verifyStart = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            assertEquals(AltchaChallengeProtocol.Outcome.VERIFIED,
                    protocol.verify(solved, "master", "registration", "flow-1", "SEND_CODE").outcome);
        }
        long verifyMicros = (System.nanoTime() - verifyStart) / 200L / 1_000L;
        System.out.println("[ALTCHA-BENCH] verify mean=" + verifyMicros + "us over 200 calls");
        // 预算上界（50ms）远高于实测个位毫秒，只拦截异常退化而非精确计时。
        assertTrue(issueMicros < 50_000L, "issue latency " + issueMicros + "us exceeds budget");
        assertTrue(verifyMicros < 50_000L, "verify latency " + verifyMicros + "us exceeds budget");
    }

    private static ObjectNode addSolution(JsonNode node, long number) {
        ObjectNode copy = ((ObjectNode) node).deepCopy();
        copy.put("number", number);
        return copy;
    }

    private static String sha256Hex(String value) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte item : digest) {
            hex.append(Character.forDigit((item >> 4) & 0xF, 16)).append(Character.forDigit(item & 0xF, 16));
        }
        return hex.toString();
    }

    /** 手动推进的测试时钟，避免依赖真实睡眠。 */
    private static final class MutableClock extends Clock {
        private volatile Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advanceSeconds(long seconds) {
            instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
