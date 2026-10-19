# 企业宽功能面退役：当前差距与执行约束

- 状态：**退役未完成；当前源码仍含企业管理与公开契约**。
- 核对日期：2026-10-19，基于本仓 HEAD `4e286ac2089c4babbc55e4236f3c9a0054b0601b` 的源码；未查询实际部署或数据库。
- 历史决定：企业宽功能面退出，保留 CA 认证；旧文档最终目标为保留 `sys_enterprise`、`sys_enterprise_ca`。该目标不是已完成事实，也不是数据库删除授权。
- [现行专题：enterprise-capability-retirement-plan-20261015](031-enterprise-capability-retirement-plan-20261015.md) 保留两表/五表与只读契约的历史变更过程；不再并列作为执行口径。

## 1. 当前事实

| 边界 | 当前源码证据 | 结论 |
| --- | --- | --- |
| 管理 HTTP | [EnterpriseController](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/interfaces/EnterpriseController.java) 映射 `/admin/enterprise`，另有 Auth/Qualification/Subject/CA Controller | 宽功能面仍存在，不能宣布已退役 |
| 公开 SDK | [EnterpriseAdministrationOperations](../../integrations/administration-api/src/main/java/org/apollo/integration/admin/api/principal/enterprise/EnterpriseAdministrationOperations.java) 包含查询、保存与更新；另有 Auth/Qualification/Subject/CA 与 Onboarding 契约 | 需完整盘点消费与调用链，旧“5 个接口”不能代表当前全部范围 |
| CA 身份读取 | [AdministrationCaIdentityFacade](../../authorization-server/src/main/java/org/apollo/oauth/administration/principal/infrastructure/adapter/AdministrationCaIdentityFacade.java) 使用 EnterpriseCaRepository 与 UserIdentityQuery，并更新证书有效时间 | 不能把 CA 链路误写成纯只读或一并删除 |
| 数据映射 | Enterprise、EnterpriseAuth、EnterpriseQualification、EnterpriseSubject、EnterpriseCa 的仓储仍在 | 不能据源码存在推断实际库表状态；未执行表删除 |

## 2. 后续执行顺序

1. 盘点以上公开契约、Onboarding、用户企业关系、受保护字段、HTTP/Dubbo 适配与消费方；记录当前使用方和外部影响。
2. 对照既定“宽功能面退出、保留 CA”的目标确认最小保留契约。保留类型必须由实际 CA/主体需求证明，不能自动恢复旧企业读取面。
3. 先迁移/停用消费方，再实施接口与服务收敛，补断言防止重新暴露；每步单独记录代码与消费方验证。
4. 数据库退役另列迁移方案：确认数据归属、备份、外部依赖和回滚后再执行。此文不授权删除任意表。
5. 通过 CA、租户隔离、主体绑定和受保护字段回归后，进入目标环境验收。

## 3. 完成条件

宽功能接口与运行期装配按确认清单退出；CA 链路持续有效；消费方完成迁移；数据处理有环境证据。当前未满足这些条件。未满足前，只记录现状和缺口，不标记退役完成。
