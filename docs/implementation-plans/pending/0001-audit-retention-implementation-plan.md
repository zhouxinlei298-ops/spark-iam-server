# 审计留存周期实施计划

> pending 编号 **0001**（原编号 020）。

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../../deploy/current-environment-acceptance-20261019.md)。

- 日期：2026-09-23
- 状态：**设计完成、待实施**（优先级低于真机演练与开发/测试环境部署）
- 覆盖仓库：`spark-iam-server`（表、Job 与控制器均在本仓；Phase 2 手动入口治理与前端联动涉及 `spark-user-web`）〔2026-11-15 校准：原稿写 `apollo-user-center`，系产品化迁移前旧称〕
- 前置核查：代码与迁移脚本静态核实，未连接数据库

> **现状校准（2026-11-15，对照最新实现）**
>
> 1. **手动删除入口已部分下线**：`sys_login_log` 的 `DELETE /delete` + `/delete-batch`、`sys_platform_flow_resolution_audit` 的 `DELETE /delete` 已于 2026-10-31（051 评审修复批次）移除；§8 治理表已按当前源码重写，P2-2 由「移除手动删除」改为「移除 `save`/`update` 残余写入口」。
> 2. **表清单补录**：`sys_client_auth_attempt`（凭据尝试防护记录，登录防护域高频写入）已存在但原稿 §1.2 未列——0014 方案还将 ALTER 该表，立项时必须补入留存范围。
> 3. **058 A-11 交叉**：管理面已引入全局表写守卫（`GlobalTableWriteGuardInterceptor` + `GlobalTableRegistry`）；实施时核对审计表族在 registry 的纳管/豁免口径，§8 治理属纵深清理而非唯一防线。
> 4. **归档边界**：本计划 Phase 1 归档落点=数据库归档表、Phase 2 P2-4 才切对象存储；对象存储归档的正式设计归 [0002 审计归档与历史查询](0002-audit-archive-history-query-plan-20261006.md)，实施时以 0002 为准，勿在此另造一套 OSS 归档。
> 5. **管理端触发端点**（§6 `POST /admin/platform/audit-retention/trigger`）属破坏性动作：实施时按 051/A-07 登记 sensitive-operation 场景与写门禁（场景基数现行为 27）。

---

## 1. 背景与现状

### 1.1 为什么需要留存策略

安全审计表、操作日志、登录日志当前无自动清理机制，长期运行将导致：

- 数据库表无界增长，影响查询性能与备份窗口。
- `sys_iam_audit_outbox` 的 `SENT` / `DEAD_LETTER` 行持续累积。
- 部分审计表仍暴露手动修改接口（删除入口已于 2026-10-31 部分下线，残余面见 §8 现状版）。

### 1.2 当前留存状态核查结论

| 表 | 用途 | 当前状态 | 留存建议默认 | 建议下限 | 建议上限 |
|---|---|---|---|---|---|
| `sys_iam_audit_record` | 安全审计最终事实表 | **无清理** | 1095 天（3 年） | 365 天 | 3650 天 |
| `sys_iam_audit_outbox` `SENT` | 安全审计投递完成态 | **无清理** | 30 天 | 7 天 | 90 天 |
| `sys_iam_audit_outbox` `DEAD_LETTER` | 安全审计死信 | **无清理** | 180 天（处置后再延 30 天） | 90 天 | 365 天 |
| `sys_operate_log` | 业务操作审计 | **无清理** | 730 天（2 年） | 180 天 | 1825 天 |
| `sys_login_log` | 登录日志 | **无清理** | 730 天（2 年） | 180 天 | 1825 天 |
| `sys_protected_field_reveal_audit` | 受保护字段明文揭示审计 | **无清理** | 1095 天（3 年） | 365 天 | 3650 天 |
| `sys_social_provider_secret_audit` | 社交供应商密钥审计 | **无清理** | 1095 天（3 年） | 365 天 | 3650 天 |
| `sys_platform_flow_resolution_audit` | Flow 解析审计 | **无清理**；有手动删除 | 180 天 | 90 天 | 365 天 |
| `sys_platform_flow_event_outbox` `SENT` | Flow 配置事件投递完成态 | **无清理** | 14 天 | 3 天 | 30 天 |
| `sys_platform_flow_event_outbox` `FAILED` | Flow 配置事件失败 | **无清理** | 90 天 | 30 天 | 180 天 |
| `sys_client_auth_attempt` | 凭据尝试防护记录（滑动窗口 + 锁）〔2026-11-15 补录，原稿遗漏〕 | **无清理**；高频写入 | 90 天 | 30 天 | 180 天 |
| `sys_iam_event` | IAM 可观测性事件 | **已有留存**（30 天） | 30 天（维持现状） | — | 90 天 |

### 1.3 已有留存模式参考

`IamObservabilityRetentionJob` 已实现：

- 数据库租约表 `sys_iam_event_retention_lease`（`lock_name` UNIQUE，条件 UPDATE 原子获锁）。
- 有界批次删除（`batchSize` + `maxBatchesPerRun`）。
- 配置上下界校验（fail-closed）。

本计划直接复用该模式，不引入 ShedLock 或 Redis 锁等新依赖。

---

## 2. 设计决策

### 2.1 触发方式

| 决策 | 内容 |
|---|---|
| **定时任务为主** | 每天凌晨自动执行，保证不遗忘 |
| **管理端手动触发为辅** | 运维兜底：大迁移后积压、首次上线、合规审查前补清 |
| **手动触发不绕过租约** | 手动触发也竞争同一把 DB 租约，获取失败返回 HTTP 409 |

### 2.2 竞争控制

采用 DB 租约模式，复用 `sys_iam_event_retention_lease` 表：

- 新增 `lock_name = 'iam-audit-retention'` 一行。
- 条件 UPDATE 原子获锁：`WHERE lock_name = ? AND (locked_until < ? OR locked_by IS NULL)`。
- 实例崩溃后 `locked_until` 超时自动释放。
- 不需要 Redis / ZooKeeper / ShedLock 等额外基础设施。

**为什么不用分布式锁：**

- 清理目标就是数据库表，锁与数据源天然同域。
- DB 不可用时任务自然不执行，语义合理。
- 项目已有成熟模式，运维心智负担最小。

### 2.3 删除幂等性

`DELETE WHERE id IN (已删 id)` 是 no-op。即使租约超时导致两个实例并发执行同一批 ID，也不会产生数据错误。

### 2.4 归档前置

`archive-required = true` 时，删除流程为：

1. `SELECT id FROM table WHERE time_col < cutoff LIMIT batch_size`。
2. 将选中行写入归档存储（数据库归档表或对象存储）。
3. 计算归档摘要（SHA-256）。
4. 验证摘要正确。
5. `DELETE WHERE id IN (...)`。

任何一步失败则跳过 DELETE，保留原始行。

### 2.5 有界执行

| 参数 | 默认 | 上限 | 说明 |
|---|---|---|---|
| `batchSize` | 1000 | 5000 | 防止单次 IN 子句过长或锁表 |
| `maxBatchesPerRun` | 50 | 100 | 单次最多删 5 万行，防拖库 |

### 2.6 调度时间

```
03:00  IamObservabilityRetentionJob    # sys_iam_event（已有）
03:30  AuditRetentionJob               # 审计相关表逐表执行
```

错开执行避免资源竞争。每个 job 使用独立的 `lock_name`。

---

## 3. 需要新增的数据库对象

### 3.1 留存执行台账表

```sql
CREATE TABLE IF NOT EXISTS sys_audit_retention_run (
    id                  BIGINT       NOT NULL,
    policy_version      VARCHAR(32)  NOT NULL,
    trigger_type        VARCHAR(16)  NOT NULL,
    table_name          VARCHAR(128) NOT NULL,
    cutoff              TIMESTAMP(3) NOT NULL,
    scanned_count       INT          NOT NULL DEFAULT 0,
    archived_count      INT          NOT NULL DEFAULT 0,
    deleted_count       INT          NOT NULL DEFAULT 0,
    batch_count         INT          NOT NULL DEFAULT 0,
    archive_ref         VARCHAR(512),
    archive_sha256      CHAR(64),
    status              VARCHAR(16)  NOT NULL,
    error_message       TEXT,
    started_at          TIMESTAMP(3) NOT NULL,
    finished_at         TIMESTAMP(3),
    created_at          TIMESTAMP(3) NOT NULL,
    PRIMARY KEY (id)
);
```

此表 append-only，不自动清理（量极低，每天最多几十行）。

### 3.2 补充 retention 索引

MySQL：

```sql
ALTER TABLE sys_iam_audit_record ADD INDEX idx_iam_audit_record_retention (occurred_at, id);
ALTER TABLE sys_operate_log ADD INDEX idx_operate_log_retention (start_time, id);
ALTER TABLE sys_login_log ADD INDEX idx_login_log_retention (login_date, id);
ALTER TABLE sys_protected_field_reveal_audit ADD INDEX idx_protected_reveal_audit_retention (created_at, id);
```

Kingbase：

```sql
CREATE INDEX IF NOT EXISTS idx_iam_audit_record_retention ON sys_iam_audit_record (occurred_at, id);
CREATE INDEX IF NOT EXISTS idx_operate_log_retention ON sys_operate_log (start_time, id);
CREATE INDEX IF NOT EXISTS idx_login_log_retention ON sys_login_log (login_date, id);
CREATE INDEX IF NOT EXISTS idx_protected_reveal_audit_retention ON sys_protected_field_reveal_audit (created_at, id);
```

### 3.3 `sys_iam_event_retention_lease` 新增锁行

```sql
INSERT INTO sys_iam_event_retention_lease (id, lock_name, locked_by, locked_until, updated_at)
SELECT next_id, 'iam-audit-retention', NULL, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_iam_event_retention_lease WHERE lock_name = 'iam-audit-retention');
```

幂等：已存在则跳过。

### 3.4 死信处置字段（Phase 2 可选）

```sql
ALTER TABLE sys_iam_audit_outbox ADD COLUMN resolved_at TIMESTAMP(3) DEFAULT NULL;
```

Phase 1 不加此字段，使用固定 180 天 + `require-manual-resolution: true`（不自动删除死信，仅告警）。

---

## 4. 配置模型

```java
@ConfigurationProperties(prefix = "spark-iam.audit-retention")
public class AuditRetentionProperties {
    private boolean enabled = false;
    private String policyVersion;
    private boolean archiveRequired = true;
    private boolean dryRunFirst = true;
    private String cron = "0 30 3 * * ?";
    private int batchSize = 1000;
    private int maxBatchesPerRun = 50;
    private int leaseSeconds = 600;
    private Map<String, TableRetention> tables = new LinkedHashMap<>();
}

public class TableRetention {
    private int days;
    private boolean requireManualResolution = false;
}
```

### 4.1 推荐初始配置

```yaml
spark-iam:
  audit-retention:
    enabled: true
    policy-version: "2026-09-23"
    archive-required: true
    dry-run-first: true
    cron: "0 30 3 * * ?"
    batch-size: 1000
    max-batches-per-run: 50
    lease-seconds: 600
    tables:
      security-audit-record:
        days: 1095
      protected-field-reveal-audit:
        days: 1095
      social-provider-secret-audit:
        days: 1095
      operate-log:
        days: 730
      login-log:
        days: 730
      flow-resolution-audit:
        days: 180
      security-audit-outbox-sent:
        days: 30
      flow-event-outbox-sent:
        days: 14
      security-audit-outbox-dead-letter:
        days: 180
        require-manual-resolution: true
      flow-event-outbox-failed:
        days: 90
        require-manual-resolution: true
```

### 4.2 配置校验规则

- `days` 必须 >= 下限值（按表定义），否则启动失败。
- `archiveRequired = true` 时，归档失败不删除。
- `requireManualResolution = true` 时，不执行自动删除（仅告警 / 手动触发确认后删除）。
- `enabled = false` 时不执行任何删除（安全关闭）。

---

## 5. Java 实现结构

```
iam/audit/retention/
├── application/
│   └── AuditRetentionService.java
├── domain/
│   └── repository/
│       ├── AuditRetentionRunRepository.java
│       └── AuditRetentionLeaseRepository.java
├── infrastructure/
│   ├── config/
│   │   ├── AuditRetentionConfiguration.java
│   │   ├── AuditRetentionProperties.java
│   │   └── AuditRetentionClockConfiguration.java
│   ├── entity/
│   │   └── AuditRetentionRun.java
│   ├── job/
│   │   ├── AuditRetentionJob.java
│   │   └── AuditRetentionLease.java
│   ├── mapper/
│   │   └── AuditRetentionRunMapper.java
│   ├── repository/
│   │   └── AuditRetentionRunRepositoryImpl.java
│   └── store/
│       └── AuditRetentionStore.java
└── interfaces/
    └── AuditRetentionController.java
```

### 5.1 执行流程伪代码

```
@Scheduled(cron = properties.cron)
public void run() {
    if (!properties.enabled) return;
    if (validateConfig() fails) { log.error; return; }

    LocalDateTime now = clock.now();
    if (!lease.tryAcquire(instanceId, now, now + leaseSeconds)) return;

    try {
        for (entry : properties.tables) {
            if (entry.requireManualResolution) continue;
            executeTable(entry.key, now.minusDays(entry.days));
        }
    } finally {
        lease.release(instanceId, now);
    }
}

private void executeTable(String tableName, LocalDateTime cutoff) {
    AuditRetentionRun run = createRun(tableName, cutoff);
    try {
        for (batch = 0; batch < maxBatchesPerRun; batch++) {
            List<Long> ids = store.selectExpiredIds(tableName, cutoff, batchSize);
            if (ids.isEmpty()) break;
            if (archiveRequired) {
                archive(ids);
                verifyArchiveDigest();
            }
            int deleted = store.deleteByIds(tableName, ids);
            run.addBatch(ids.size(), deleted);
            if (ids.size() < batchSize) break;
        }
        run.complete();
    } catch (Exception e) {
        run.fail(e);
    } finally {
        runRepository.save(run);
    }
}
```

---

## 6. 管理端 API

### 6.1 手动触发

```
POST /admin/platform/audit-retention/trigger
{
  "dryRun": true,
  "tables": ["security-audit-record"]
}
```

| 场景 | 行为 |
|---|---|
| `dryRun = true` | 只查询将被删除的行数与时间范围，不执行 DELETE |
| `dryRun = false` | 真正执行，走 DB 租约 + 有界批次 |
| 租约被占用 | 返回 HTTP 409 |

### 6.2 查询留存执行状态

```
GET /admin/platform/audit-retention/runs?page=1&size=20
GET /admin/platform/audit-retention/runs/latest
```

---

## 7. 可观测性

| 指标 | 类型 | 说明 |
|---|---|---|
| `apollo.audit_retention.scanned` | Counter | 扫描到的行数 |
| `apollo.audit_retention.archived` | Counter | 归档的行数 |
| `apollo.audit_retention.deleted` | Counter | 删除的行数 |
| `apollo.audit_retention.batch_limit_reached` | Counter | 达到批次上限次数 |
| `apollo.audit_retention.failed` | Counter | 执行失败次数 |
| `apollo.audit_retention.lease_acquired` | Counter | 获取租约成功次数 |
| `apollo.audit_retention.lease_rejected` | Counter | 获取租约失败次数 |
| `apollo.audit_retention.dead_letter_backlog` | Gauge | DEAD_LETTER 当前积压数 |

---

## 8. 手动写入口治理（2026-11-15 按当前源码重写）

| 表 | 当前接口（实测） | 建议动作 |
|---|---|---|
| `sys_social_provider_secret_audit` | `POST /save`、`POST /update`、`DELETE /delete`（另有 import/export 脚手架） | 移除写/删入口：审计记录不应手动修改/删除 |
| `sys_platform_flow_resolution_audit` | `POST /save`、`POST /update`（`DELETE /delete` 已于 2026-10-31 下线） | 移除 save/update：由 retention job 统一清理 |
| `sys_login_log` | `POST /save`、`POST /update`（`DELETE /delete`、`/delete-batch` 已于 2026-10-31 下线） | 移除 save/update：由 retention job 统一清理 |
| `sys_operate_log` | 无删除/修改接口 | 维持只写入、只查询 |
| `sys_iam_audit_record` | 无修改/删除接口 | 维持只写入、只查询 |
| `sys_iam_audit_outbox` | 只有只读 metrics | 维持只读 |
| `sys_client_auth_attempt` | 防护域内部写入，无管理端 CRUD | 维持；由 retention job 清理 |

Phase 1 不移除（避免影响现有前端功能），Phase 2 与前端联动移除残余 `save`/`update`。

---

## 9. 分阶段实施

### Phase 1：核心安全审计留存（优先级最高）

| # | 动作 | 前置 |
|---|---|---|
| P1-1 | 新增 `sys_audit_retention_run` 表 + retention 索引 DDL | 开发/测试环境可用 |
| P1-2 | 新增 `AuditRetentionProperties` + 配置校验 | — |
| P1-3 | 新增 `AuditRetentionJob` + DB 租约 | — |
| P1-4 | 实现 `security-audit-record` 清理（含归档） | P1-1, P1-2 |
| P1-5 | 实现 `security-audit-outbox-sent` 清理 | P1-1 |
| P1-6 | `DEAD_LETTER` 告警 + 手动触发 dry-run | P1-3 |
| P1-7 | 单元测试：租约竞争、幂等删除、归档失败不删、配置越界拒绝 | — |
| P1-8 | 集成测试：本地 DB 全链路 | P1-1 至 P1-6 |

验收标准：

- 测试环境开启后，`SENT` 超过 30 天的行被清理。
- `sys_iam_audit_record` 超过 1095 天的行被归档后清理。
- 多实例并发时只有一个实例执行删除。
- 归档失败时不执行 DELETE。
- `sys_audit_retention_run` 记录每次运行结果。

### Phase 2：运维日志与管理端治理

| # | 动作 |
|---|---|
| P2-1 | `operate-log` / `login-log` / `flow-resolution-audit` / `client-auth-attempt` 清理 |
| P2-2 | 移除审计表残余 `save`/`update` 写入口（删除类入口已于 2026-10-31 下线；与前端联动） |
| P2-3 | `DEAD_LETTER` 加 `resolved_at` 字段，支持处置后删除 |
| P2-4 | 对象存储归档（替代 Phase 1 的数据库归档表） |

### Phase 3：完善

| # | 动作 |
|---|---|
| P3-1 | Flow Outbox `SENT` / `FAILED` 清理 |
| P3-2 | 租户级留存周期（如需差异化） |
| P3-3 | 外部 SIEM 集成 / 对象存储生命周期策略 |

---

## 10. 风险与缓解

| 风险 | 缓解 |
|---|---|
| 归档存储不可用导致无法删除 | 归档失败时不删除，原始行保留；告警通知 |
| 大表首次清理耗时长 | dry-run 预估行数；有界批次逐步消化 |
| 配置错误导致过早删除 | 下限校验 fail-closed；`archiveRequired=true` 强制先归档 |
| 手动触发与定时并发 | 共用 DB 租约，获取失败返回 409 |
| DB 租约表单点 | `lock_name` UNIQUE + 条件 UPDATE，无额外基础设施依赖 |
| 审计表被手动删除绕过 retention | Phase 2 移除手动删除入口 |

---

## 11. 验收清单

- [ ] `sys_audit_retention_run` 表已创建并写入记录
- [ ] retention 索引已创建（MySQL + Kingbase）
- [ ] `sys_iam_event_retention_lease` 已有 `iam-audit-retention` 行
- [ ] 配置校验：`days` 低于下限时启动失败
- [ ] 配置校验：`archiveRequired=true` 时归档失败不删除
- [ ] 多实例并发：只有一个实例获锁执行
- [ ] 手动触发：dry-run 返回预估行数；实际触发走租约
- [ ] 删除幂等：重复执行同一批次 ID 不产生错误
- [ ] 有界执行：达到 `maxBatchesPerRun` 后停止，下次继续
- [ ] 指标：deleted / archived / failed / lease 等指标已注册
- [ ] 告警：DEAD_LETTER 积压超阈值时触发
- [ ] 文档：配置参考已更新

---

## 12. 当前优先级

本计划为**设计完成、待实施**状态。当前优先级排序：

1. 真机演练开发与测试环境部署（当前最高优先级）
2. 本审计留存计划实施（Phase 1）
3. Phase 2 / Phase 3（视 Phase 1 反馈排期）

实施启动时，从 Phase 1 P1-1 开始按序执行。
