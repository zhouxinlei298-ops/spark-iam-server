# 保护键域切换与密文字段清空记录（2026-10-14）

## 结论

数据保护策略的应用标识与密钥域已从 `apollo-user-center` 切换为 `spark-iam-server`，并完成新密钥初始化：

- `protection-policy.json`：`applicationId=spark-iam-server`；`keyVersions` 与 4 个 profile 的
  `keyReference=spark-iam-server:pii`（version 1，SM4-GCM，NACOS，ACTIVE）。
- Nacos `apollo-user-iam.yaml`：`protection.sdk.application.id=spark-iam-server`（与策略保持一致）。
- Nacos 新增 `APOLLO_DATA_PROTECTION_KEY / apollo-data-protection:keys:spark-iam-server:pii:1`
  （wrappedDek + keyVersion=1 + SM4-GCM + ACTIVE），由本地启动的 `EmbeddedKeyMaterialBootstrap` 自动发布。

本地启动证据（关闭与本项无关的 OSS 运行时后启动）：`Published missing wrapped DEK for key reference
spark-iam-server:pii version 1` → `Embedded data protection startup gates passed, profiles=4, bindings=39,
descriptorCount=10` → `Tomcat started on port(s): 8701` → `Started IamServerApplication`。

## 存量密文清空（重新初始化的配套动作）

切换前库内仅剩 admin 用户（`1248084109452902400`）的 EMAIL/PHONE 两处 `adp:v1:` 密文及 2 行投影。
执行前备份：`/tmp/spark-iam-key-domain-20261014-134909/`（`sys_users` master 行 + 2 行投影 + 4 行组织范围）。

| 项 | 处理前 | 处理后 |
| --- | ---: | ---: |
| `sys_users.email` / `phone_number` 密文 | 各 1 | 均为 `NULL` |
| `sys_protected_field_value` | 2 | 0 |
| 其它受保护业务表 `adp:v1:` 前缀 | 0 | 0 |

旧键域物料 `apollo-data-protection:keys:apollo-user-center:pii:1` 保留在 Nacos 中作为回滚证据；
当前策略不再引用它，运行期不会再读取。

## 验证

- `mvn -pl authorization-server -am -DskipTests compile`：BUILD SUCCESS。
- `mvn -pl authorization-server test`：1477 项，仅剩既有失败 `SsoSessionEffectTest`、
  `AuthorizationInteractionControllerContextBindingTest`。
- `mvn -pl user-web-bff test`：162 项通过（与 authorization-server 同批并发运行时曾出现 3 项 Redis 共享状态
  偶发失败，单独复跑通过；本项改动不涉及 BFF）。
- 本记录不包含目标环境验收；生产切换需按同一顺序执行策略发布、Nacos 键域发布与存量密文处置。
