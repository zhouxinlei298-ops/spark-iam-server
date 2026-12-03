# 060：数据源 SSRF 信任集反向移植（uc「信任集跟随主数据源」）登记（2026-12-03）

> 提示词 19 批次：两仓工单数据源 SSRF 校验口径统一。apollo-user-center 已于同日早些时候
> 演进出「信任集跟随主数据源」机制（uc 回归记录
> `docs/migration/20261203-datasource-workorder-port-regression.md` 第四节修订），本仓按用户裁决
> 反向吸收；本文件为 iam 侧实施登记。

## 裁决与语义

- **信任地址 = 主数据源地址**：动态数据源目标与 `spring.datasource.url` 主库同一数据库地址时
  自动放行（工单目标库与主库同址是业务常态），无需 Nacos 登记。
- `spark-iam.datasource.allowed-cidrs` 降级为**可选补充网段**（主库异址的多库部署逃生口），
  默认无需配置。
- 异址私网/回环/链路本地（含 169.254.169.254 元数据）/通配/组播仍 fail-closed；公网照常放行；
  主数据源 URL 缺失或 host 解析失败 = 空信任集，同样 fail-closed（解析失败=空集结果缓存，防反复 DNS）。

## 实现（以 uc 现行实现为模板，差异仅包根/属性前缀/异常契约）

| 项 | 内容 |
|---|---|
| `ConfiguredDatasourceTargetPolicy` | 注入 `Environment` 懒解析主数据源 JDBC URL（键序 `spring.datasource.url` → `spring.datasource.druid.url` → `spring.datasource.dynamic.datasource.master.url`；**dev/prod Nacos 物料实证键形为首位 `spring.datasource.url`**，`iam-deploy/spark-iam-server/dev/spark-iam-server.yaml:46`）→ host 提取 → InetAddress 信任集缓存；`requireAllowed` 改 `isPrimaryDatasourceAddress || isAllowedByCidr`；拒绝文案同步「动态数据源目标须与主数据源同一数据库地址，异址网段需登记 spark-iam.datasource.allowed-cidrs」 |
| `DatasourceSecurityProperties` | javadoc 更新（allowedCidrs 降为可选补充网段）；属性前缀 `spark-iam.datasource` 不变 |
| `DatasourceTargetPolicy` 端口接口 | 仅 javadoc 同步信任集语义；方法签名不变 |
| 异常契约 | 保持 iam 惯例 `ResponseStatusException(HTTP 400)`，非 uc 的 ArgumentException（HTTP 200 + 业务码） |

边界（与 uc/SUW 源版一致）：IPv6 字面量 host 与 Oracle legacy thin 形态不在校验范围；
多栈机器上 `localhost` 解析出 `::1` 而信任集仅含 IPv4 主库地址时不匹配（IP 字节比较语义，两仓一致）。

## 测试（mvn -pl authorization-server test，Zulu-8）

`ConfiguredDatasourceTargetPolicyTest` 重写为 15 例全绿：信任集用例（主库同址放行含回环形态、
异址私网拒绝、公网放行、cidrs 补充放行、空信任集 fail-closed、主源解析失败=空集、畸形 cidr 不放行，
MockEnvironment 法抄 uc 同名测试）+ 既有拒绝矩阵（回环/私网/链路本地/元数据/通配、CIDR 登记、
cidr 不匹配、无法解析、databaseName 字符黑名单）。
全模块 **2366 例 0 失败**（134 skipped 为既有口径），BUILD SUCCESS。

## 真机验证

本仓真机启动验证归用户（环境复杂，可选）；单测覆盖为必做项已完成。uc 侧同日真机三态已验
（同址放行/异址拒绝/公网放行，见 uc 回归记录）。

## 提交

独立提交于 `feature-otel`（严禁推送；推送/合并/发包归用户）。
