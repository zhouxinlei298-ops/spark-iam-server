# 知识库（编号即阅读顺序）

本目录是 `spark-iam-server` 的知识库，编号按新成员阅读顺序编排：先基线，再领域模型，再机制与契约，最后编码约束细则。

| 编号 | 文档 | 内容 |
| --- | --- | --- |
| 01 | [工程与运行基线](01-engineering-baseline.md) | 技术栈、构建与运行、Profile 与配置来源、Dubbo、进程入口、资源处理、多租户实现机制、代码组织模式 |
| 02 | [授权服务器交互模型](02-spark-iam-authorization-interactions.md) | 授权主体、授权方式、BFF、SSO、Bearer、扩展授权、流程图（本地 images/） |
| 03 | [OAuth 响应契约实现机制](03-oauth-response-contract-mechanism.md) | path 契约、三层 Servlet 边界、SPI 失败翻译、唯一渲染与写出 |
| 04 | [OAuth Server DDD 契约（标准版）](04-oauth-server-ddd-contract.md) | 系统职责与角色边界、模块化单体与依赖方向、债务基线、路由所有权、会话凭证、安全基线、Contract 边界、ADR 0001–0019 决策索引 |
| 05 | [OIDC 用户身份字段契约](05-oidc-user-identity-field-contract.md) | `preferred_username`、`username`、`name`、`nickname` 的来源、快照和禁止回退规则 |
| 06 | [SparkIAM OAuth SPI 目录](06-iam-spi-catalog.md) | SPI ID、接口、实现、Guard、类别和失败语义的跨模块索引 |
| 07 | [安全机制说明](07-iam-security-mechanisms-20261110.md) | 管理面受众、租户头信任、功能级授权、退出意图与确认版本、BFF 流程、路径迁移、存储 SPI |
| 08 | [OAuth 2.0 兼容与 OAuth 2.1 安全基线](08-oauth-security-baseline.md) | 完整细则（`AGENTS.md` 为摘要红线）：兼容标注、AuthCode+PKCE S256、禁止 Grant、凭证不出 URL/日志、RFC 清单 |
| 09 | [协议实现约束](09-protocol-implementation-constraints.md) | 完整细则：错误模型隔离、SparkIAM 常量唯一所有者、单一权威实现、Issuer 稳定、回归清单 |
| 10 | [数据库查询约束（归纳版）](10-database-query-constraints.md) | 归纳细则（5 组）：MyBatis-Plus 统一、双数据库兼容、事务与协调、注释强制、查询纪律 |

补充说明：

- `images/` 为 02 文档引用流程图。
- 应用客户端密钥机制文档已移出本仓库。
- 架构决策记录（ADR）见 04 契约 §7 索引。
