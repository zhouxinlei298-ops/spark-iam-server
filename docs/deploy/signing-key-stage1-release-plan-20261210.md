# 发布单：签名密钥阶段 1 无痕切换（0006 阶段 1，managed 启用）

> 状态：**预案，未执行**（2026-12-10 编制）。执行前提见 §2 前置确认；任一检查点失败即回滚（§8）。
>
> **dev 演练记录（2026-12-10）**：dev 已按本单完成切换——`sys_iam_sign_key` 出现 ACTIVE 行、登录闭环成功（授权码 + PKCE 签发正常，即引导与 DB 分支签名链路生效）；容器内挂载已确认。dev 操作环境无 kubectl 权限，Pod 日志与 Pod 重建持久性验证未现场采集：库行留证待补 SELECT 输出，持久性验证顺延至 dev 下次重启观察（预期 `bootstrap skipped`）。生产执行仍按本单全量留证。
> 设计依据：[0006 签名密钥引导与收敛计划](../implementation-plans/pending/0006-signing-key-bootstrap-and-convergence-plan-20261209.md)第 9 节阶段 1 与 4.10；运维口径：[003 runbook「存量迁移（0006 阶段 1）」](../implementation-plans/003-spark-iam-productization-kt1-signing-key-runbook-20260815.md)。
> 发布物提交：spark-iam-server `8cf6874`（阶段 0）、`4711f8b`（P1）、`2f81fa3`（集成修复）、`40f3749`（文档）。

## 1. 拓扑与前置确认记录（2026-12-10 用户确认）

| 项 | 确认结果 |
| --- | --- |
| 部署形态 | Docker Compose × 2 物理机（每机一容器），一起停机部署 |
| 停服窗口 | 接受（部署窗口即停服窗口，无需逐实例摘流量）——满足 0006 触发条件 2 |
| private-key-root | `${APOLLO_SECURITY_KEY_DIR}/signing`（与 keyring/protection 同根子目录）；**各自本地盘**（路径一致、内容独立） |
| 执行分支 | 两容器**并发启动引导**（本地双实例真库集成已验证该路径） |
| 库表 | `sys_iam_sign_key` 生产已建（以库为准；执行前按 §4 只读复核） |
| issuer | 生产自检：Discovery issuer 与存量 token `iss` 一致 |
| 密钥 | F3 存量迁移：引导导入当前制品内私钥（`kid=apollo-resource-20260815-01`），切换无痕 |

## 2. 发布物清单

1. spark-iam-server 新版镜像（含阶段 0/P1 代码与两个集成修复，提交 `8cf6874..40f3749`）；
2. iam-deploy `prod/spark-user-iam.migrated.yaml`（bootstrap 段 + `private-key-root: ${APOLLO_SECURITY_KEY_DIR}/signing` 占位符已更新，随镜像发布同步到生产 Nacos）；
3. 引导源文件 `bootstrap-jwk.json`（F3 单键私有 JWK，制作见 §5.3，分发两台宿主）；
4. Compose 部署差异（§5.5：signing 目录挂载 + 引导源挂载）。

## 3. 注意事项

- 引导源是**单键私有 JWK**；制品内 `json/jwks.json` 是 JWK Set（`{"keys":[...]}`）——制作时必须取首键导出，不做其他转换（0006 §4.11 格式区别）。
- 引导源属于生产敏感物：0400、不入 Git、不进日志与工单。
- 并发引导收敛语义：两容器同时启动，先入库者 CREATED、后到者经唯一键冲突收敛为成功；本地双实例集成已验证（0006 §12 修订记录 2026-12-10 条）。
- 本发布**不含**：`bootstrap.source=generated`、allow-classpath-source、私钥材料删除（阶段 2 废止动作另行发布单）。

## 4. 基线采集（改配置前执行并留证）

```bash
# 1) JWKS 基线：规范化 SHA-256 与首键 kid
curl -s https://oauth-admin.zjnjzx.com/api/.well-known/jwks.json \
  | python3 -c "import sys,json,hashlib;d=json.load(sys.stdin);print('kid=',d['keys'][0]['kid']);print('keys=',len(d['keys']));print('sha=',hashlib.sha256(json.dumps(d,sort_keys=True).encode()).hexdigest())" \
  | tee baseline-jwks.txt
# 2) 库行基线（生产库只读）
# SELECT key_id,state,active_key_marker,state_version FROM sys_iam_sign_key;  -- 预期 0 行
# 3) token 样本：取一个存量 access token（原样保存，供切换后复验）
# 4) 登录成功率基线：取切换前 1 小时监控值
```

另做库表只读复核（以库为准）：`sys_iam_sign_key` 表存在、列与唯一约束同 iam-deploy dev SQL 定义、无私有参数列。

## 5. 实施步骤（停机窗口内按序执行）

### 5.1 停止两台宿主的容器

`docker compose down`（或等价命令）；确认 8701/服务端口无监听、上游无流量进入。窗口计时开始。

### 5.2 准备目录（两台宿主各自执行）

```bash
SEC_ROOT=<生产 APOLLO_SECURITY_KEY_DIR 对应宿主目录>   # 与 keyring 挂载同根
mkdir -p "$SEC_ROOT/signing" && chmod 700 "$SEC_ROOT/signing"
chown <容器运行UID>:<GID> "$SEC_ROOT/signing"
mkdir -p "$SEC_ROOT/bootstrap-src"                   # 只读引导源目录（与 signing 分离）
```

### 5.3 制作并分发引导源（两台宿主内容一致）

从当前生产运行镜像内导出首键并规范化为单键 JWK（规范化 = `JWK.parse(json).toJSONString()` 的字节，与引导器 store 落盘口径一致；可在本地对同版本镜像执行后分发）：

```bash
# 在本地对生产同版本镜像执行：
docker run --rm --entrypoint sh <生产镜像> -c 'cat /app/classes/json/jwks.json' > jwkset.json   # 路径按镜像实际调整
python3 - <<'PY'
import json
jwkset = json.load(open('jwkset.json'))
first = jwkset['keys'][0]
assert first.get('d'), 'keys[0] must be private'
open('bootstrap-jwk.json','w').write(json.dumps(first, sort_keys=True))
PY
chmod 400 bootstrap-jwk.json
sha256sum bootstrap-jwk.json   # 记入发布单，两台宿主核对一致
```

分发：scp 到两台宿主 `$SEC_ROOT/bootstrap-src/bootstrap-jwk.json`（0400）；两台 `sha256sum` 输出必须一致。

### 5.4 生产 Nacos 配置变更（发布前完成，停机窗口内生效）

把 iam-deploy `prod/spark-user-iam.migrated.yaml` 的 `signing-key` 段同步到生产 Nacos `spark-user-iam.yaml`，关键差异：

```yaml
      signing-key:
        jwk-set-file: ${APOLLO_SIGNING_JWK_FILE:classpath:json/jwks.json}
        managed:
          enabled: true                          # ← 由 false 切换
          private-key-root: ${APOLLO_SECURITY_KEY_DIR}/signing
        bootstrap:
          source: jwk-file
          jwk-file: ${APOLLO_SECURITY_KEY_DIR}/bootstrap-src/bootstrap-jwk.json
          allow-classpath-source: false          # 显式 jwk-file 源不需要 classpath 开关；保持关闭更安全
        refresh:
          enabled: true                          # P1 收敛器灰度开启
          interval-millis: 5000
          initial-delay-millis: 8000
```

> 说明：`bootstrap.jwk-file` 指向宿主挂载的引导源绝对路径（容器内路径）；`allow-classpath-source` 置 true 仅作为兜底（本次源为挂载文件，不会读 classpath）；`refresh.enabled=true` 使双容器运行期收敛生效（interval 5s）。

### 5.5 Compose 部署差异（两台宿主同步修改）

```yaml
    environment:
      # 生产已存在的 APOLLO_SECURITY_KEY_DIR 保持不变（keyring/protection 引用不变）
    volumes:
      - <SEC_ROOT>/security:/app/security        # 既有挂载（keyring/protection/bootstrap-src 同根）
      # signing 目录位于 ${APOLLO_SECURITY_KEY_DIR}/signing，随 security 根目录挂载即可；
      # 若 security 未整目录挂载，则单独增加：
      # - <SEC_ROOT>/signing:/app/security/signing
```

### 5.6 并发启动两容器

`docker compose up -d`（两台宿主在窗口内先后启动即可，间隔不限）。两实例将并发引导：先入库者 `created`，后到者经唯一键冲突收敛。

## 6. 检查点记录表（全部通过才放流量）

| # | 检查点 | 命令/证据 | 结果 |
| --- | --- | --- | --- |
| 1 | 启动日志：`signing-key bootstrap created kid=apollo-resource-20260815-01`（至少一台）或 `skipped`（另一台） | `docker logs <容器> 2>&1 \| grep 'signing-key bootstrap'` | ☐ |
| 2 | 库内仅一条 ACTIVE | `SELECT key_id,state,active_key_marker,state_version FROM sys_iam_sign_key;` → 1 行 ACTIVE | ☐ |
| 3 | JWKS 与基线一致（首键 kid、双实例一致、count=1） | 检查点 1 中基线比对；两宿主分别 curl `/.well-known/jwks.json` | ☐ |
| 4 | 新签发 token 的 kid 与基线一致；切换前签发的 token（§4 样本）调受保护接口仍通过 | token 解码 header.kid；受保护接口探测 | ☐ |
| 5 | 登录闭环：完整授权码 + PKCE 换取 token 成功 | 前端真实登录一次 | ☐ |

任一失败 → 执行 §8 回滚，窗口内修复后重试；两台宿主留证后放流量。

## 7. 放流量与业务窗口观察

放流量后观察一个业务窗口：登录成功率、401/403 比例、资源服务验签失败告警、JWKS 请求成功率；库内 ACTIVE 仍唯一。无异常即阶段 1 完成，进入 §9 阶段 2 轮换倒计时（一个发布周期内）。

## 8. 回滚方案（任一检查点失败时）

1. 两容器 `docker compose down`；
2. 生产 Nacos 配置回退：`managed.enabled=false`（bootstrap/refresh 段保留不生效）；
3. 两容器重新启动（文件分支走 classpath 原密钥，kid/公钥与切换前一致，无痕）；
4. 复核 §6 检查点 3/4/5 后放流量；
5. 留证：失败检查点现象、`sys_iam_sign_key` 行与 root 文件清单（演练数据不清除，交下一轮发布单评估）。

回滚无密钥变化：managed 引导写入的库行与 root 文件保留原样即可（文件模式不读它们）。

## 9. 阶段 2 轮换编排（阶段 1 完成后一个发布周期内，另一发布单）

1. 管理面 publish 新私钥（新 kid，`iam-prod-rs256-<yyyyMM>`）；新键文件落在**接收管理请求的容器**所在宿主 root；
2. **受控复制**：把新键文件复制到另一台宿主 root 同路径（0400，校验摘要一致）——各自本地盘拓扑的既定编排（003「受限私钥目录准备」第 4 条）；
3. 管理面 activate：旧键自动 RETIRED；JWKS 变为"新 ACTIVE 公钥 + 旧公钥"；
4. 借助收敛器（已开启）两实例 ≤2 个周期收敛；验证新 token 用新 kid、旧 token 仍可验；
5. 旧 token 全部过期后 revoke 旧键；
6. 旧键 RETIRED 文件保留至重叠期结束；随后按 0006 §4.10 裁决另行发布"文件模式回退废止 + 私钥材料删除"发布单（不可逆，需确认 dev/local 一并迁移完成）。

## 10. 角色与签字

| 角色 | 职责 | 签字/日期 |
| --- | --- | --- |
| 变更审批人 | 批准本发布单与窗口；确认终止条件 | |
| Key 保管人 | 引导源制作与分发双人复核 | |
| 应用运维 | 停机窗口执行 §5、检查点记录 | |
| DBA | §4 库表只读复核与行数基线 | |
| 安全审计员 | 切换后审计事件核查（SIGNING_KEY_STATE_CHANGED，reason=BOOTSTRAP_INITIAL） | |

> 留证归档：基线输出、检查点表、镜像与配置差异、回滚（如有）全部贴入本文档对应小节；不记录任何密钥材料或 token 原文。
