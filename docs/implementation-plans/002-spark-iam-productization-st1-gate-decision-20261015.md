# SparkIAM 产品化 ST1 门禁决策记录（2026-10-15）

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 状态：**已决定，作为 ST1 开工依据**。本记录替代此前“等待五角色外部签署和不可变仓库上传”的绝对阻塞口径；
> 生产发布门禁不因此放宽。

## 1. 决策背景

原 [现行专题：spark-iam-productization-st1-gate-decision-20261015](002-spark-iam-productization-st1-gate-decision-20261015.md) 将以下三项作为 ST1 开工前置：

1. ADR-01 / ADR-02 / ADR-04 外部签署；
2. 本地 candidate 上传不可变仓库；
3. 完整数据库脚本下的真实性能基线。

长期等待外部签署会让代码先行的工作无法形成可验收版本。按 2026-10-15 决策，采用以下替代口径。

## 2. 决策

| 原门禁 | 新口径 | 责任与证据 |
| --- | --- | --- |
| ADR-01/02/04 签署 | 由决策人 admin 在 2026-10-15 记录批准时间、范围和限制，视为 ST1 开工门禁满足 | 本文件 + roadmap 决策记录 |
| 不可变 candidate | 当前 commit + `LOCAL_CANDIDATE_ONLY` SHA-256 清单作为 ST1 开发基线；不可变仓库上传、发布 URL 和审批记录继续作为发布包 A 门禁 | 本地候选清单与 commit |
| 真实性能基线 | 先在现有开发/测试数据库上建立可重复的临时合成基线，记录环境、数据量、并发、吞吐和 P95/P99；生产绝对阈值继续作为发布门禁 | 性能基线记录 |
| roadmap §16 九项签署 | 由 admin 逐项记录“批准 / 有条件批准 / 延后”，不等待五角色会签 | roadmap 决策补录 |
| CI | 继续不作为 ST1 放行门禁 | 保持现状 |

## 3. ST1 可以开始的范围

- `SecurityDomainRef`、最小 ProtocolPolicy SPI；
- Apollo 四链路灰度接入；
- PKCE / `private_key_jwt` / 扩展 Grant 策略、allowlist、影子模式和 fail-closed 测试；
- 与 `spark-iam-server` 的消费接口和兼容测试。

不在本次口径内放宽的内容：

- 发布包 A / B 和 M1 的不可变制品、审批、生产告警和回滚证据；
- 生产真实性能阈值；
- KMS / Vault / HSM；
- 生产数据库、多节点、真实客户端和真实 IdP 验收。

## 4. 临时性能基线建议

1. 使用现有开发/测试库结构，不等待 `0001–0019` 完整脚本。
2. 使用固定数据集、固定并发档位和固定 JVM 参数，至少重复三轮。
3. 记录：授权码、token、JWKS、introspection 的吞吐、P50/P95/P99、错误率、CPU、内存和 Redis 延迟。
4. 结果标记为 `PROVISIONAL`，只能用于 ST1 开发回归和相对比较，不能替代生产性能门禁。
5. 生产准备阶段按真实数据规模重新执行并替换为正式基线。

## 5. 结论

ST1 从 `NOT STARTED / BLOCKED` 调整为 **条件开工（Conditionally Unblocked）**。
开发可以开始；发布包 A/B、生产性能、目标数据库、多节点和 KMS/HSM 仍是独立发布门禁。
