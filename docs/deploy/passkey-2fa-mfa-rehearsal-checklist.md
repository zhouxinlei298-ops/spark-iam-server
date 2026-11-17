# Passkey 与附加验证：执行步骤清单（演练 + 维护窗口）

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 使用说明

| 项目 | 内容 |
| --- | --- |
| 配套文档 | [passkey-2fa-mfa-release-and-rehearsal.md](passkey-2fa-mfa-release-and-rehearsal.md) |
| 适用范围 | 先在预发/演练环境按本清单全量走一遍，通过后再在维护窗口执行生产 |
| 记录要求 | 每一步都要留下命令、输出摘要、执行人、时间；失败即触发对应回滚分支 |
| 前置结论 | 本清单未执行前，不得声称迁移、灰度、回滚或真实设备验收已完成 |

角色：`R1` 发布负责人、`R2` DBA、`R3` 后端、`R4` 前端、`R5` 验收人。

---

## 阶段 0：准备（T-3 天）

- [ ] 0.1 `R1` 确认三仓分支与提交：`spark-iam`（feat-passkey，已提交 `ff1abf4`）、`apollo-user-center`、`spark-user-web`；记录各仓库 commit SHA。
- [ ] 0.2 `R1` 归档脚本与构件指纹：`0020-authentication-passkey-cutover-mysql.sql`、`…-kingbase.sql` 的 SHA-256；SparkIAM 各模块版本号。
- [ ] 0.3 `R3` 配置核对（Nacos / 环境变量）`spark-iam.enabled=true`。
- [ ] 0.4 `R3` 配置核对 `spark-iam.authorization-server.production-mode=true`、`issuer` 固定外部地址、`key-mode=provided`、`storage-mode=redis`、`allow-legacy-secret=false`、`pkce-policy=s256-only`。
- [ ] 0.5 `R3` 配置核对 `spark-iam.authorization-server.mfa-resend-cooldown >= 5s`（生产模式校验强制，缺失或过短会导致启动失败）。
- [ ] 0.6 `R3` 配置核对 `spark-iam.flow.session.storage-mode=redis`、`spark-iam.flow.session.ttl=5m`。
- [ ] 0.7 `R3` 配置核对 `spark-iam.verification.encryption-key`：Base64 AES 密钥（16/24/32 字节），与密钥管理流程登记一致；缺失时 TOTP/短信绑定与校验 fail-closed。
- [ ] 0.8 `R3` 配置核对 `spark-iam.passkey.clients`：**map key 必须用方括号写法** `"[<tenantId>:<clientId>]"`
      （写成 `tenantId:clientId` 会被 Spring 宽松绑定归一化成 `tenantIdclientId`，表现为"Passkey is not enabled for this client"）；
      `rp-id` 为登录域名可注册父域；`origins` 必须是**精确安全 origin**（HTTPS；本地开发可额外使用 `http://localhost`），
      且无 path/query/fragment。除 `localhost` 外的任意 `http://` origin 仍会被拒绝。
- [ ] 0.9 `R3` 配置核对 `spark.iam.deployment.browser-origin` 指向租户交互页外部源地址；登录/Consent/附加验证页面由 Apollo `TenantInteractionPageUrlResolver` 解析，**不要**再配置已废弃的静态 `pages.mfa` / `external-mfa`。
- [ ] 0.10 `R4` 确认前端可拉取新增依赖 `qrcode@1.5.4`（私有 registry 凭据可用），`pnpm-lock.yaml` 与 `package.json` 匹配。
- [ ] 0.11 `R3` 记录 Redis 部署键前缀（interaction store 与 Flow session 共用部署级前缀），用于阶段 3 排空。

## 阶段 1：预检（T-1 天）

- [ ] 1.1 `R3` SparkIAM 构建：`export JAVA_HOME=$(/usr/libexec/java_home -v 1.8); mvn -o install -DskipTests` → 全部 SUCCESS；Boot3 线用 JDK 17/21 单独构建。
- [ ] 1.2 `R3` Apollo 后端回归：`mvn -o test -pl authorization-server` → 通过；仅允许既有 introspection golden vector 用例失败，并在记录中标注为已知既有失败。
- [ ] 1.3 `R4` 前端检查：`pnpm run type-check`、`pnpm exec vitest run` → 通过。
- [ ] 1.4 `R3` 依赖边界：`mvn dependency:tree` 证明 `iam-authentication` 仅依赖 `iam-core`，Yubico 只在 `iam-webauthn`；输出归档。
- [ ] 1.5 `R3` 路由契约：`VerificationCredentialControllerTest`、`PasskeyManagementControllerTest`、`AuthenticationLayeringGuardTest` 通过；`/oauth/interactions/resume` 是唯一交互提交入口。
- [ ] 1.6 `R3` 下线引用核对：主源码与测试中不存在 `/oauth/interactions/mfa/*`、`/admin/personal/mfa/*`、`/admin/user-mfa/resetTotp`、`MFA_REQUIRED`、`mfa_required`（历史实施文档除外）。
- [ ] 1.7 `R5` 演练环境：从生产备份恢复一份库（或等体量影子库）+ 同版本 Redis + 与生产一致的 Nacos 配置，用于阶段 2–9 全流程演练。

## 阶段 2：备份（窗口开始前）

- [ ] 2.1 `R2` MySQL 全量可恢复备份，记录路径、校验值、完成时间。
- [ ] 2.2 `R2` KingbaseES 全量可恢复备份，记录路径、校验值、完成时间。
- [ ] 2.3 `R2` 导出当前 `sys_application_mfa` 与目标 `sys_application_verification_policy` 快照，用于映射核对。
- [ ] 2.4 `R3` 备份当前发布包、`spark-iam.*` 与 `spark.iam.deployment.*` 配置、Flow 定义（默认 + 租户自定义）、迁移状态表。
- [ ] 2.5 `R1` 演练环境执行一次「备份 → 恢复 → 启动」，确认回滚路径可用。

## 阶段 3：冻结与排空

- [ ] 3.1 `R1` 入口层停止新建授权交互（Token 端点按既有策略处理）。
- [ ] 3.2 `R1` 查询 interaction store 与 Flow session 剩余 TTL，等待自然过期或按部署前缀强制清理。
- [ ] 3.3 `R3` 确认排空后无残留（旧 `mfaChallengeId` JSON 不得再被加载，交互上下文已使用 `verificationChallengeId`）。
- [ ] 3.4 `R1` 冻结期间禁止其他变更发布。

## 阶段 4：执行 DDL（窗口内，不可逆项最后执行）

- [ ] 4.1 `R2` 执行 `scripts/sql/spark-iam-migration/mysql/0020-authentication-passkey-cutover-mysql.sql`，记录时间与输出。（旧脚本集已废弃）
- [ ] 4.2 `R2` 执行 `scripts/sql/spark-iam-migration/kingbase/0020-authentication-passkey-cutover-kingbase.sql`（按该库工具要求单事务执行）。（旧脚本集已废弃）
- [ ] 4.3 `R2` 校验脚本内置 postcheck 两条结果均为 `0`：`pending_webauthn_challenge`、`invalid_verification_policy`。
- [ ] 4.4 `R2` 二次确认备份完成后，允许脚本执行 `DROP TABLE sys_user_mfa`（该动作不可回滚）。
- [ ] 4.5 `R2` 抽样核对策略映射：`channel_priority` → `allowed_verification_methods` + `default_verification_method`；`target_acr` → `urn:spark-iam:acr:pwd-otp`；`remember_device = 0`。
- [ ] 4.6 `R3` 撤销旧 trusted device（第一版全量失效，只保留审计）。

## 阶段 5：同批发布

- [ ] 5.1 `R3` 发布 SparkIAM 构件 + Apollo 后端（同一批次，禁止只发一侧）。
- [ ] 5.2 `R4` 同批发布 Apollo Web（契约已变更：无 `mfaRequired`/`mfaChannel`/`mfaMaskedTarget`，交互类型只有 `verification_required`）。
- [ ] 5.3 `R3` 启动检查：生产模式校验通过、加密密钥生效（TOTP 绑定不报密钥缺失）、RP 配置 Bean 正常装配。
- [ ] 5.4 `R1` 记录发布版本、实例数、启动时间。

## 阶段 6：核心认证回归（窗口内必做）

- [ ] 6.1 `R5` 密码登录（无 2FA 策略）→ 直接签发授权码。
- [~] 6.2 `R5` 密码 + TOTP 策略 → 进入 `verification_required`，TOTP 通过后签发授权码；Passkey 登录不触发 2FA。
      2026-09-15 本地 curl 实测：错误密码返回 `invalid_credentials`；正确密码进入 `verification_required` 并获得 TOTP challenge；再次 `verification.begin` 仍返回 `verification_required`，不再转成 `server_error`。有效 TOTP、Consent 与授权码交换已在本地 API 验证，Passkey 真实设备路径未验证。
      验证码错误码与前端映射已加回归：TOTP / 短信 / 恢复码预期失败返回 HTTP 400 / `verification_code_invalid`，前端显示可重试提示；密钥缺失等基础设施失败仍为 `server_error`，前端显示“验证服务暂时不可用”。
      2026-09-15 演练：admin 密码登录进入 TOTP 校验，TOTP 校验成功返回 `consent_required`；Consent 提交返回 `bff/callback?code=...`。曾出现的 `invalid_session` 已定位为 resume 再暂停时误用新 sessionId，修复为继续使用原 Flow lease reference。
- [ ] 6.3 `R5` 密码 + 短信策略 → 首次发送、重发冷却（60s）、错误码、过期码各验一次。
- [ ] 6.4 `R5` 恢复码 → 一次性消费成功；重复使用被拒绝；重新生成后旧码立即失效。
- [ ] 6.5 `R5` Passkey 登录（平台认证器 + USB 密钥各一次）→ 撤销后立即不可用。
- [ ] 6.6 `R5` 社交登录 → 已有绑定直接完成；无绑定进入 `ACCOUNT_BINDING_REQUIRED`。
- [ ] 6.7 `R5` Consent + Token → 授权码 + PKCE、refresh 轮换、撤销、introspection、JWKS 与迁移前一致。
- [ ] 6.8 `R5` 负例：未知 method、跨租户 credential、跨应用 RP 冲突、过期 challenge、旧 `mfa_required` 交互类型 → 全部 fail-closed 且不泄露主体存在性。
- [ ] 6.9 `R5` 附加验证页切换 TOTP ↔ 短信 ↔ 恢复码 → 旧 challenge 失效，必须重新签发。
- [ ] 6.10 `R5` 日志与审计抽样 → 无验证码、恢复码、TOTP secret、完整 assertion / attestationObject。
- [~] 6.11 `R5` 未绑定 TOTP 的账号 → 密码后在**同一次交互内**下发绑定挑战（`enrollmentRequired=true` + 一次性
      `otpAuthUri`），动态码校验通过即激活凭据并继续原交互（验证 → Consent → 授权码），不再以
      `verification_enrollment_required` 结束登录。
      2026-09-15 本地 curl 实测：临时账号（无凭据）密码后返回 `verification_required` + `enrollmentRequired=true` +
      `otpAuthUri`，用该 secret 生成动态码提交返回 `consent_required`，凭据行由 DISABLED 转为 ACTIVE；Consent 提交返回
      `bff/callback?code=...`。已绑定账号（admin）走已绑定路径，不出现 `enrollmentRequired`。
      2026-09-15 真实浏览器实测（Chrome，本地 3000 + 8701）：登录页 → 密码 → 附加验证页渲染绑定二维码与
      「绑定并继续」→ 输入动态码 → 授权确认页 → 「同意并授权」→ 地址回到 `http://localhost:3000`，后端完成授权码交换
      并建立 BFF 会话；凭据行由 DISABLED 转为 ACTIVE。之后 SPA 落到 `/500`：`user-web-bff` 仍调用
      `/admin/personal/info`，而提供该路由的 `PersonalController` 已在 `2cbe944d0` 删除 → 恒 404 → `/bff/session`
      500。**这是所有账号都会遇到的既有缺陷（P0，与登录/附加验证链路无关）**——已在 2026-09-15 修复：
      恢复只读 `GET /admin/personal/info`（身份级自服务，忽略租户选择），并补入控制器基础路径基线。
      2026-09-15 收敛后复测（新构件 + 新前端）：登录页 → 附加验证页（二维码由新端点
      `GET /oauth/interactions/{id}/totp/enrollment` 提供，展示模型与挑战数据均不含 `otpAuthUri`）→ 动态码 →
      授权确认页 → 「同意并授权」→ 回调完成；凭据行 DISABLED → ACTIVE。同样以 `/500` 结束于上述既有缺陷。
      2026-09-15 P0 修复后复验：链路同上，但「同意并授权」后**落在管理台首页**（`http://localhost:3000/`，
      含个人身份信息、平台状态与功能导航），后端不再出现 `Unable to load personal identity information`。
      这是本项目首次录得"密码 + 交互内绑定 TOTP + Consent + 授权码 + 管理台首页"浏览器端到端成功。
- [~] 6.12 `R3` SSO 会话时序：附加验证 / Consent 未完成时**不得**出现会话 Cookie；只有交互真正结束（签发授权码）
      才下发 `Set-Cookie`。
      2026-09-15 本地 curl 实测：密码步骤与附加验证步骤响应均无 `Set-Cookie`；交互完成返回
      `location=.../bff/callback?code=...` 的同一次响应才出现 `SPARK_IAM_SSO_TEST=...`。
      验证失败（错误 TOTP）不创建会话，也不会按主体全局撤销既有 SSO 会话。
- [x] 6.13 `R4` 前端改动的生效路径：**已修复** `spark-user-web` 的 Vite `server.watch.ignored`（原先只有否定规则，
      等价于不监听应用 `src/**`），现在只忽略 `node_modules/.git/dist/target/*.log`，应用源码恢复 HMR。
      注意 dev server 会执行 `vite-plugin-eslint`，前端改动仍需先通过 `pnpm lint:check` 与 `pnpm type-check`。
- [ ] 6.14 `R5` 绑定材料读取端点：`GET /oauth/interactions/{interactionId}/totp/enrollment?csrf_token=...`
      仅在交互 + CSRF + 归属校验通过时返回一次性 `otpauth` URI（`Cache-Control: no-store`、不消费材料）；
      错误 CSRF 返回 `invalid_interaction`，无待确认绑定或归属不符返回 `not_found`；交互展示模型与挑战公开数据
      中不得出现 `otpAuthUri` / `otpauth://`。
- [~] 6.15 `R5` 用户设置模块：布局（资料卡 + 基础信息/安全设置页签 + 登录与验证方式 + 恢复与兜底 + 授权与同意 +
      账号安全概览）与数据渲染。
      2026-09-15 浏览器实测：全部区块渲染正常；"已授权应用"在修复前端路径漂移后正确显示应用/范围/时间。
      发现并修复：前端自服务路径仍指向已删除的 `/admin/personal/*`（保存基本信息、查看/撤销授权三处），
      表现为页面 404 提示；已改为 `/admin/personal/*`。
      2026-09-16 追加：概览卡改为"进度行 + 分段刻度 + 方式图标 + 状态标签"版式，并按**服务端能力**下发清单项——
      `GET /admin/personal/verification-credentials/capabilities` 返回当前主体真正可用的方式
      （短信：租户内存在允许 SMS_OTP 的启用策略或主体已绑定；Passkey：租户+客户端能解析出 WebAuthn RP 或主体已登记；
      TOTP/恢复码：宿主已注册处理器）。本地 master 实测下发 `["TOTP","RECOVERY_CODE"]`，概览显示「1/2」，
      不再出现无法完成的"短信附加验证 / Passkey 登录 待配置"。
- [~] 6.16 `R5` Passkey 注册：真实浏览器点击「添加 Passkey」到凭据写入。
      2026-09-15 本地 HTTP 实测：**未通过**，被两项阻断——(1) RP 配置 map key 需方括号写法 `"[tenant:client]"`；
      (2) `WebAuthnRpConfiguration` 要求精确 HTTPS origin，`http://localhost:3000` 被拒绝（options 接口 500）。
      2026-09-16 更新：已按 W3C 安全上下文口径放行精确 `http://localhost` origin（不包含 `127.0.0.1` 或其它 HTTP host），
      Nacos `apollo-user-iam.yaml` 已启用 `"[master:master]"` / `rp-id=localhost` / `http://localhost:3000`；
      8701 `/actuator/configprops` 实际绑定为 `clients.master:master`。RP 配置缺失/非法也已收敛为 HTTP 400 与明确文案。
      真实浏览器「添加 Passkey」→ WebAuthn ceremony → Touch ID → 数据库凭据写入仍未完成：Touch ID 必须由用户本人执行，
      且本轮 CUA 浏览器通道不可用、Chrome AX 树退化为菜单节点，不能冒充真实浏览器证据。
- [ ] 6.17 `R3` 契约守卫：`BffAdministrationPathContractTest` 通过——BFF 主源码与前端自服务模块引用的
      `/admin/**` 路径必须存在于授权服务器；身份级自服务控制器必须留在 `/admin/personal` 前缀下。

> 2026-09-15 本地补充证据：8701 clean package 后启动健康检查 `UP`；错误密码日志为 `invalid_credentials`，正确密码 Flow 日志到 `TASK_CHALLENGE` / `verification_required`；未出现 `tenant required` 或 `Unable to begin verification`。损坏 TOTP 密文故障路径输出完整原始堆栈，且对外保持 `server_error`。该证据不替代本清单的完整 TOTP 完成、Consent、Token、多节点与真实设备验收。

## 阶段 7：解冻与灰度

- [ ] 7.1 `R1` 解除入口冻结，恢复新交互受理。
- [ ] 7.2 `R1` 在 1 个内部租户开启 Passkey：只展示登录入口，密码与既有恢复方式保持可用。
- [ ] 7.3 `R1` 观察 24h：登录成功率、取消率、失败分类、平均耗时、challenge 争夺次数、`iam_authorization_server_verification_failures_total`。
- [ ] 7.4 `R1` 无异常后按租户 / 应用分批扩大，每批保留回滚开关。

## 阶段 8：多节点并发验证（灰度期，需多实例）

- [ ] 8.1 `R3` WebAuthn challenge：两实例同时 claim 同一 `challengeId` → 只有一个条件更新命中。
- [ ] 8.2 `R3` 短信 challenge：同上作用于 `sys_verification_challenge` → 只有一次消费成功，重放被拒绝。
- [ ] 8.3 `R3` claim 后终止实例 → challenge 从 `VERIFYING` 进入终态，不长期悬挂。
- [ ] 8.4 `R3` 恢复码并发消费 → 只有一次成功。
- [ ] 8.5 `R3` Passkey sign count 并发更新 → 乐观锁 `version` 生效，不丢更新。
- [ ] 8.6 `R3` Flow session resume 重放 → 只有一次成功。
- [ ] 8.7 `R3` 修改租户 RP 配置 → 多实例缓存最终一致、原子替换。

## 阶段 9：真实设备验收（灰度期，人工）

> 本期范围（2026-09-14 收敛）：**只用平台认证器** —— macOS 笔记本（Safari + iCloud Keychain、
> Touch ID）、iPhone（Face ID/Touch ID）、Windows 设备（Windows Hello）、Android 手机
> （Google Password Manager / 厂商密钥库）；浏览器覆盖 Chrome / Edge 桌面 + Safari。
> **USB / FIDO2 安全密钥本期不做、不验收，后续实现**（见下方 9.5；口径与 SparkIAM 台账 T-26 `DEFERRED` 一致）。

- [ ] 9.1 macOS Safari + iCloud Keychain：注册 / 登录 / 跨设备同步凭据可用 / sign count 不误判。
- [ ] 9.2 iOS Safari + iCloud Keychain：布局、Face ID / Touch ID 解锁、取消后重试。
- [ ] 9.3 Chrome / Edge 桌面平台认证器：Windows Hello / Touch ID、提示文案正确。
- [ ] 9.4 跨设备 hybrid：扫码 / 蓝牙通道可用，超时提示明确。
- [~] 9.5 USB 安全密钥（**DEFERRED，本期不验收**）：需要 PIN 与不需要 PIN 两种路径；后续实现时解冻。
      说明：注册参数未固定 `authenticatorAttachment`，USB/roaming 认证器协议上未被拒绝，本期记为"未验证"。
- [ ] 9.6 删除与恢复：撤销后立即失效、恢复码可用、可重新注册。
- [ ] 9.7 记录每台设备型号、浏览器版本、时间、结果与截图。

## 阶段 10：回滚决策矩阵

- [ ] 10.1 仅 Passkey 异常 → 关闭租户/应用 Passkey 开关并隐藏前端入口，保留已注册凭据；无数据丢失。
- [ ] 10.2 附加验证模型整体异常 → 恢复迁移前数据库备份 + 上一版发布包，不做运行时双链路回退；丢弃窗口期内新增 Passkey 与新绑定。
- [ ] 10.3 仅前端异常 → 回滚前端静态资源到上一版，后端保持不变。
- [ ] 10.4 需部分保留新表重升 → 新表标记 quarantine，禁止旧代码或重升级代码直接信任，人工核对后再放行。
- [ ] 10.5 任一回滚后重跑：密码、Passkey、社交、TOTP、短信、恢复码、Consent、Token 生命周期、撤销、JWKS。

---

## Go / No-Go 检查表

| 门禁 | 通过条件 | 演练环境 | 生产窗口 |
| --- | --- | --- | --- |
| 构建与测试 | SparkIAM + Apollo + Web 检查全绿（既有失败单独标注） | [ ] | [ ] |
| 备份可恢复性 | 备份已恢复验证并成功启动 | [ ] | [ ] |
| DDL 与 postcheck | 两库脚本成功且 postcheck 为 0 | [ ] | [ ] |
| 排空 | 无活跃 interaction / Flow session 残留 | [ ] | [ ] |
| 核心回归 | 阶段 6 全部通过 | [ ] | [ ] |
| 并发 | 阶段 8 全部通过 | [ ] | [ ] |
| 真实设备 | 阶段 9 通过（9.1–9.4、9.6–9.7）；9.5 USB 为 DEFERRED，不阻塞 | [ ] | [ ] |
| 回滚预案 | 三级回滚路径已演练并指定执行人 | [ ] | [ ] |
| 灰度 | 试运行租户指标正常 | [ ] | [ ] |

「生产窗口」列任一为空时，不得解除冻结。

## 执行前待确认事项

1. ~~是否需要在授权交互内提供受控的附加验证绑定入口~~ **已实现（2026-09-15）**：策略声明可绑定候选方法且方法
   处理器声明 `supportsEnrollment` 时，未绑定凭据的账号在同一次授权交互内完成绑定（TOTP 二维码 + 动态码）；
   策略未声明候选或方法不支持绑定时，仍以 `verification_enrollment_required` fail-closed 并下发宿主引导。
2. 是否启用 WebAuthn Conditional UI（当前仅按钮触发）。
3. `userChoiceAllowed` 是否需要在策略快照中显式暴露（当前以允许集合大小近似）。

---

## 演练状态回填（2026-09-23，演练 R5）

证据文档：原 `036-dev-test-rehearsal-evidence-20260923.md` 属旧迁移期交付记录，已随旧脚本目录一并废弃。本轮在 `127.0.0.1:3340` 演练库 + 本地运行期完成阶段 0/1/2/4 与阶段 5.3、阶段 6 的**可本地验证子集**；需要部署流水线、影子环境、目标国产库实例、多节点或真机的阶段标记为未验证，**本轮不给 Go 结论**。

| 阶段 | 状态 | 证据 / 未验证说明 |
| --- | --- | --- |
| 0 准备 | 部分完成 | 0.1 三仓分支/提交已记（`apollo-user-center` `0f5c7bf7b`、`spark-iam` `f8558b1`、`spark-user-web` `b77b9f0`）；0020 MySQL 脚本 SHA-256 已归档；0.3–0.9 配置核对见证据文档 R4。0.2 构件版本号、0.10 私有 registry 凭据、0.11 Redis 前缀记录未单独归档 |
| 1 预检 | 部分完成 | 1.1 spark-iam `BUILD SUCCESS`；1.2 `authorization-server` `Tests run: 1264, Failures: 0, Errors: 0, Skipped: 1`；1.3 前端 `type-check` + `vitest`（29 文件 / 134 用例）通过；1.5/1.6 由同一套件覆盖。1.4 `dependency:tree` 归档、1.7 影子环境未做 |
| 2 备份 | 部分完成 | dev/test 全量转储 + `sys_application_mfa` 快照表；2.2 Kingbase 备份、2.4 发布包/Flow 定义快照、2.5 备份→恢复→启动演练未做 |
| 3 冻结与排空 | 不适用 | 演练库无线上流量，无旧版本实例可冻结/排空 |
| 4 执行 DDL | MySQL 部分完成 | 4.1 MySQL 0020 已在 dev/test 执行并留证（postcheck 两条为 0）；4.2 Kingbase 版未执行（无实例）；4.3 已核对；4.4 备份确认后执行了 `DROP TABLE sys_user_mfa`（两库该表原本 0 行）；4.5 抽样核对完成（`channel_priority` NULL → `TOTP`/`TOTP`、`target_acr` → 历史别名后由 0028 收敛为 `urn:spark-iam:acr:mfa`）；4.6 撤销旧可信设备未做 |
| 5 同批发布 | 仅本地启动项 | 5.3 本地启动成功：`deployment trusted domain verified: primaryHost=localhost`、Tomcat 8701、`Started UserCenterApplication in 23.38 seconds`、Dubbo 绑定 data-protection provider、启动日志无 ERROR。5.1/5.2/5.4 未做（无部署环境） |
| 6 核心认证回归 | 部分完成 | 已取得运行期契约证据：discovery 200（`issuer=http://localhost:3000/api`、`S256`、`acr_values=[pwd,mfa,mfa-strong]`）、JWKS 200、health 200（`db/redis/nacos/sentinel` UP）、合法 PKCE 授权请求 302 到租户登录交互页、`plain` PKCE 与 `redirect_uri` 不匹配被拒（`invalid_request`）。6.1–6.15 中的密码/多因素登录、短信/恢复码/社交/Consent/Token 交换、负例矩阵与审计抽样**未执行** |
| 7 真机验收 | 未验证 | 无设备与浏览器环境 |
| 8 多节点并发 | 未验证 | 单实例 |
| 9 平台认证器 / USB | 未验证（9.5 为 DEFERRED） | 与已定边界"USB/FIDO2 不做"一致，不阻塞 |
| 10 回滚决策矩阵 | 未验证 | 未演练回滚路径 |
| 11 Go / No-Go | 未验证 | 前置阶段未完成，不给结论 |

补充：阶段 4 的 DDL 演练过程中发现并修复 `0036` 的 MySQL 5.7 兼容缺陷（`VIEW_TABLE_USAGE` 不存在），修正记录见证据文档 §2.3；同时确认 `0036` 的"摘要重算"前置在真实环境必须显式排入维护窗口（证据文档 §5.1，真实环境清单 §2 已给出命令）。
