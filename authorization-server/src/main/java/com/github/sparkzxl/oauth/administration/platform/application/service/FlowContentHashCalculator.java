package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

/**
 * 规范化内容摘要计算器。
 *
 * <p>对 Flow 定义元数据和 Execution 列表做确定性排序后计算 SHA-256，
 * 用于版本追踪和快速差异判断。</p>
 *
 * <p>config 序列化走 Jackson（057）：fastjson {@code MapSortField} 语义由
 * {@code ORDER_MAP_ENTRIES_BY_KEYS} 等价替代（先 TreeMap 排序、再按键序输出，
 * 双保险保证嵌套 Map 也有序）。切换算法会使所有存量 hash 失配，属预期内：
 * 须与 {@code FlowContentHashRecalculationService} 的一次性全量重算同批执行。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-02
 */
@Component
public class FlowContentHashCalculator {

    /**
     * 专用于摘要输入串的 mapper：键序输出保证确定性；与 OssSnapshotCodec 同款先例。
     */
    private static final ObjectMapper CANONICAL_JSON =
            new ObjectMapper().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);


    /**
     * 计算定义 + Execution 列表的内容摘要。
     *
     * @param flowType    Flow 类型
     * @param displayName 展示名称
     * @param description 描述
     * @param executions  Execution 列表
     * @return 16 进制 SHA-256，64 字符
     */
    public String calculate(String flowType,
                            String displayName,
                            String description,
                            List<Map<String, Object>> executions) {
        return calculate(flowType, displayName, description, executions, null);
    }

    /**
     * 计算定义、执行步骤和结果边的内容摘要。
     * 结果边按源步骤、结果和排序号规范化，避免前端提交顺序影响版本哈希。
     *
     * @param flowType    流程类型参数
     * @param displayName display名称参数
     * @param description description参数
     * @param executions  执行参数
     * @param edges       连线参数
     * @return 字符串结果
     */
    public String calculate(String flowType,
                            String displayName,
                            String description,
                            List<Map<String, Object>> executions,
                            List<Map<String, Object>> edges) {
        return calculate(flowType, displayName, description, executions, edges, null);
    }

    /**
     * 计算定义、执行步骤、结果边与显式组的规范化内容摘要。
     *
     * <p>组定义必须参与摘要：组级 requirement / 条件 / 成员顺序的变更会改变流程语义，
     * 若不纳入指纹就会出现"同一 content_hash 下语义被改动"。成员顺序按提交顺序参与计算，
     * 组之间按 groupKey 排序消除容器顺序影响；不含组时保持与历史实现完全一致的摘要。</p>
     *
     * <p>结果边只取 sourceFlowNodeKey / targetFlowNodeKey / routeDirective / outcome /
     * label / sortNo：派生镜像列 {@code action} 已退役，不再进入摘要输入串。切换该算法会
     * 改变所有既有定义的摘要，必须与 {@code FlowContentHashRecalculationService} 的一次性
     * 重算同批执行，否则运行期门禁会以 {@code definitionHashMismatch} 拒绝解析已发布 Flow。</p>
     *
     * @param flowType    Flow 类型
     * @param displayName 展示名称
     * @param description 描述
     * @param executions  执行步骤
     * @param edges       结果边
     * @param groups      显式组定义；null 或空表示无组
     * @return 16 进制 SHA-256，64 字符
     */
    public String calculate(String flowType,
                            String displayName,
                            String description,
                            List<Map<String, Object>> executions,
                            List<Map<String, Object>> edges,
                            List<Map<String, Object>> groups) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("flowType=").append(nullToEmpty(flowType)).append('|');
        sb.append("displayName=").append(nullToEmpty(displayName)).append('|');
        sb.append("description=").append(nullToEmpty(description));

        if (executions != null && !executions.isEmpty()) {
            executions.forEach(e -> {
                sb.append('|');
                sb.append("task=").append(nullToEmpty(asString(e.get("taskId"))));
                sb.append(",req=").append(nullToEmpty(asString(e.get("requirement"))));
                sb.append(",cond=").append(nullToEmpty(asString(e.get("conditionEvaluatorId"))));
                sb.append(",cfg=").append(normalizeConfig(e.get("config")));
            });
        }

        if (edges != null && !edges.isEmpty()) {
            edges.stream()
                    .sorted((a, b) -> canonicalEdgeKey(a).compareTo(canonicalEdgeKey(b)))
                    .forEach(edge -> {
                        sb.append('|');
                        sb.append("edge.source=").append(nullToEmpty(asString(edge.get("sourceFlowNodeKey"))));
                        sb.append(",target=").append(nullToEmpty(asString(edge.get("targetFlowNodeKey"))));
                        sb.append(",directive=").append(nullToEmpty(asString(edge.get("routeDirective"))));
                        sb.append(",outcome=").append(nullToEmpty(asString(edge.get("outcome"))));
                        sb.append(",label=").append(nullToEmpty(asString(edge.get("label"))));
                        sb.append(",sort=").append(toInt(edge.get("sortNo")));
                    });
        }

        if (groups != null && !groups.isEmpty()) {
            groups.stream()
                    .sorted((a, b) -> nullToEmpty(asString(a.get("groupKey")))
                            .compareTo(nullToEmpty(asString(b.get("groupKey")))))
                    .forEach(group -> {
                        sb.append('|');
                        sb.append("group.key=").append(nullToEmpty(asString(group.get("groupKey"))));
                        sb.append(",type=").append(nullToEmpty(asString(group.get("type"))));
                        sb.append(",req=").append(nullToEmpty(asString(group.get("requirement"))));
                        sb.append(",cond=").append(nullToEmpty(asString(group.get("conditionEvaluatorId"))));
                        sb.append(",parent=").append(nullToEmpty(asString(group.get("parentGroupKey"))));
                        sb.append(",members=").append(membersCanonical(group.get("memberFlowNodeKeys")));
                    });
        }

        return sha256Hex(sb.toString());
    }

    /**
     * 规范化组成员：保持提交顺序（顺序即执行顺序），不做排序。
     *
     * @param members 组成员；支持 List 或逗号分隔字符串
     * @return 逗号分隔的成员列表
     */
    private static String membersCanonical(Object members) {
        if (members instanceof List) {
            StringBuilder sb = new StringBuilder();
            for (Object member : (List<?>) members) {
                if (member == null) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(',');
                }
                sb.append(String.valueOf(member).trim());
            }
            return sb.toString();
        }
        return nullToEmpty(asString(members));
    }

    private static String normalizeConfig(Object config) {
        if (config == null) {
            return "";
        }
        if (config instanceof Map) {
            TreeMap<String, Object> sorted = new TreeMap<>();
            ((Map<?, ?>) config).forEach((k, v) -> sorted.put(String.valueOf(k), v));
            try {
                return CANONICAL_JSON.writeValueAsString(sorted);
            } catch (Exception e) {
                throw new IllegalStateException("flow config canonical serialization failed", e);
            }
        }
        return String.valueOf(config);
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }

    private static String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static int toInt(Object o) {
        if (o == null) {
            return 0;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long toLong(Object o) {
        if (o == null) {
            return 0L;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String canonicalEdgeKey(Map<String, Object> edge) {
        // 结果边镜像列 action 已在阶段 2 退役：排序键不再保留该分量。
        return String.format("%s|%s|%010d|%s|%s|%s",
                nullToEmpty(asString(edge.get("sourceFlowNodeKey"))),
                nullToEmpty(asString(edge.get("outcome"))),
                toInt(edge.get("sortNo")),
                nullToEmpty(asString(edge.get("targetFlowNodeKey"))),
                nullToEmpty(asString(edge.get("label"))),
                nullToEmpty(asString(edge.get("id"))));
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName());
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
