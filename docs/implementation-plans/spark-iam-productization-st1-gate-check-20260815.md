# SparkIAM 产品化 ST1 开工门禁复查记录

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 状态 | 原记录：ST1 NOT STARTED / BLOCKED by external evidence；**2026-10-15 已由 [ST1 门禁决策记录](spark-iam-productization-st1-gate-decision-20261015.md) 调整为条件开工** |
| 复查时间 | 2026-08-15 08:40:54 CST |
| 复查范围 | 仅执行第一阶段人工/外部门禁证据检查；不进入 ST1 生产代码实现 |
| 记录基线 | Apollo `e62415dc55d814b4674d0c1c62b29aa2dc1723be`；SparkIAM `087fe316f74c33a0da7f9f69a9af4bd458ceaf03`；Apollo Web `894f067ebc7d976d77cbc951f5b641c35f347f32` |

## 结论

三项 ST1 放行门禁没有全部满足，本次不启动 `SecurityDomainRef`、`ProtocolPolicy` 或 Apollo 四条链路的生产实现。CI 状态未检查，也不作为本次阻塞项。

**2026-10-15 增量**：门禁口径已更新——ADR 由 admin 记录批准，本地 candidate 作为 ST1 开发基线，
真实性能先用临时合成基线。本文保留为 2026-08-15 的历史复查记录，不再作为当前阻塞结论。

本次最重要的增量证据是：SparkIAM 本地已经存在与确认 SHA 匹配的 candidate 证据包，且 SHA-256 清单全量校验通过；但该包仍是 `LOCAL_CANDIDATE_ONLY`，不可变仓库上传、发布 URL、审批记录和 Apollo 干净 Maven 本地库解析验证仍缺失。因此它只能证明本地构建完成，不能证明发布门禁闭环。

## 门禁复查

| 门禁 | 结果 | 证据与剩余条件 |
| --- | --- | --- |
| ADR-01、ADR-02、ADR-04 正式签署或替代决策 | FAIL | [ST0 基线报告](spark-iam-productization-st0-baseline.md)与[总路线](spark-iam-productization-roadmap.md)中三项均为 Proposed。复查工作区 Markdown 与 Git 历史，未找到架构、产品、安全、运维/SRE、DBA 的签署时间、签署人、范围或替代决策记录。 |
| SparkIAM `087fe316f74c33a0da7f9f69a9af4bd458ceaf03` 发布到可追溯不可变仓库 | PARTIAL / BLOCKED | 本地 candidate 包存在于 [manifest.json](../../../spark-iam/target/spark-iam-candidate-087fe316f74c33a0da7f9f69a9af4bd458ceaf03/manifest.json)：builtUtc `2026-08-14T11:45:30Z`，Java `1.8.0_462`，25 个组件、23 个 JAR，测试 1219/0/0/0。`shasum -a 256 -c SHA256SUMS` 全部 OK。但 manifest 标记 `distributionState=LOCAL_CANDIDATE_ONLY`、`immutableRepositoryUpload=PENDING`，且没有仓库 URL、上传人、审批时间或 Apollo clean-local 解析报告。 |
| authorize、token authorization-code、refresh、Flow Resume 真实性能基线 | FAIL | 工作区未找到测量报告或压测工件。ST0 报告明确记录当前指标只有计数类事件，无端到端 Timer、生产 p50/p95/p99、RPS、错误分类、CPU/GC、MySQL/Redis 次数与延迟；详见[测试与性能基线](spark-iam-productization-st0-baseline.md#测试与性能基线)。 |

## 复查命令

本次只执行文档与证据检查，未执行 Java 测试。Artifact 完整性命令为：

```bash
cd target/spark-iam-candidate-087fe316f74c33a0da7f9f69a9af4bd458ceaf03
shasum -a 256 -c SHA256SUMS
```

结果：`manifest.json`、`build.log`、`components.csv`、全部 source POM、全部 Maven artifact 和元数据均为 `OK`。

## 负责人与退出条件

| 阻塞项 | 负责人角色 | 退出条件 |
| --- | --- | --- |
| ADR 签署 | 架构 owner、产品 owner、安全 owner、运维/SRE owner、DBA | ADR-01/02/04 正式 Accepted，或记录等效替代决策；记录评审时间、决策人、范围、非功能取舍、上线责任和剩余限制。 |
| Candidate 发布 | SparkIAM release owner、构建/运维 owner | 将现有 candidate 的完整 `maven-repo/`、POM、manifest、checksum 与 build log 上传到受控不可变 candidate/release 仓库；记录 URL、上传人、审批人和 manifest Git SHA；Apollo 使用全新 Maven 本地库在 Java 8 下完成依赖树与定向测试验证。 |
| 性能基线 | SRE、DBA、性能 owner | 在固定 Java 8、部署拓扑、数据量、预热和样本窗口下，输出 authorize、token authorization-code、refresh、Flow Resume 的 p50/p95/p99、RPS、错误分类、CPU/GC、MySQL/Redis 调用次数与延迟报告，并保存原始压测工件与关联 ID。 |

三项证据闭环后，须先将确认时间、范围、决策人和剩余限制写入开工记录，才可进入 ST1 最小闭环实现。
