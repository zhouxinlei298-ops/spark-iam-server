# 架构图表

本目录保存知识库的可编辑 draw.io 源文件。图表表达稳定架构和交互约束，不记录一次性迁移步骤。

| 图表 | 内容 |
| --- | --- |
| [DDD 与模块边界](ddd-and-module-boundaries.drawio) | `authorization-server` 内部子域、`user-web-bff`、`integrations/administration-api` 与 `shared-kernel` 的长期边界 |
| [授权与 BFF 交互](authorization-and-bff-flow.drawio) | 浏览器、BFF、Spark IAM Authorization Server 和 Administration Resource API 的授权码、Bearer 与退出语义 |
| [BFF 资源访问](bff-resource-api-flow.drawio) | BFF Cookie/CSRF、下游 Bearer、外部 Bearer 客户端与 BFF Logout 的边界 |
| [密码与 CA 扩展授权](password-ca-extension-grant-flow.drawio) | 受信机密客户端、扩展 Grant、凭证验证、Token/UserInfo 的协议交互 |

![DDD 与模块边界](ddd-and-module-boundaries.svg)

![授权与 BFF 交互](authorization-and-bff-flow.svg)

![BFF 资源访问](bff-resource-api-flow.svg)

![密码与 CA 扩展授权](password-ca-extension-grant-flow.svg)

与图表配套的文字说明见[授权服务器交互模型](../spark-iam-authorization-interactions.md)。
