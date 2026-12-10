# 知识库

知识库记录已验证且可长期复用的架构结论，回答“系统为什么这样设计、边界是什么、修改时必须遵守什么”。它不承载某次迁移的操作顺序、临时脚本或逐项验收过程。

| 主题 | 入口 | 内容 |
| --- | --- | --- |
| 工程与运行基线 | [engineering-baseline.md](engineering-baseline.md) | 技术栈、构建与运行、Profile 与配置来源、Dubbo、进程入口、资源处理约定和既有代码组织模式 |
| OAuth Server DDD 架构基线 | [架构基线](oauth-server-ddd/architecture-baseline.md) | 模块、子域、路由、会话、认证和依赖方向的浓缩结论 |
| DDD 模块与子域 | [目标模块与限界上下文](oauth-server-ddd/01-target-module-boundaries.md) | 模块职责、限界上下文、表所有权和依赖约束 |
| Spark IAM 授权交互 | [授权服务器交互模型](spark-iam-authorization-interactions.md) | 授权主体、授权方式、BFF、SSO、Bearer、扩展授权和流程图 |
| 认证与 BFF | [认证交互、Bearer 与 BFF 边界](oauth-server-ddd/02-authentication-and-bff-boundaries.md) | OAuth Interaction、SSO、BFF Session、Bearer 和路由所有权 |
| 用户身份字段 | [OIDC 用户身份字段契约](oidc-user-identity-field-contract.md) | `preferred_username`、`username`、`name`、`nickname` 的来源、快照和禁止回退规则 |
| Administration 契约与故障语义 | [错误码与故障语义](oauth-server-ddd/06a-administration-error-codes.md) | 协议无关契约、错误分类、重试语义与 HTTP/Dubbo 一致性 |
| OAuth SPI 目录 | [SparkIAM OAuth SPI 目录](iam-spi-catalog.md) | SPI ID、接口、实现、Guard、类别和失败语义的跨模块索引 |
| 安全机制（本次整改） | [安全机制说明](iam-security-mechanisms-20261110.md) | 管理面受众、租户头信任、功能级授权、退出意图、退出确认版本、BFF 流程、路径迁移、存储 SPI 的问题/运作/代码链路 |
| OAuth 响应契约机制 | [OAuth 响应契约实现机制](oauth-response-contract-mechanism.md) | path 契约、三层 Servlet 边界、SPI 失败翻译、唯一渲染与写出 |
| 可编辑架构图 | [图表目录](../diagrams/README.md) | 全仓库统一图表目录：DDD 模块边界、授权与 BFF 交互等 draw.io 源文件 |
| 应用客户端密钥机制 | [应用客户端密钥机制](application-client-secret-mechanism.md) | 生成/轮换/吊销/到期整理、`{sha256}` 算法与状态机、认证侧 `clientSecretHashes` 消费、明文镜像读时门控 |
| 架构决策 | [ADR](oauth-server-ddd/adr/) | 已作出的架构取舍、约束和适用条件 |

知识库只保留经过验证的模块边界、协议约束、设计原因、流程图和长期维护规则。已完成的阶段路线、切换材料与临时交付记录已移除；Git 历史仍保留其可追溯性。
