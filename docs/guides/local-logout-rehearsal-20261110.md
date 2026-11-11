# 标准 OIDC 退出本地真机演练指南（2026-11-10）

> 用途：在本地环境真机验证 [054 标准 OIDC 退出收敛方案](../implementation-plans/054-standard-oidc-logout-plan-20261110.md)
> 的 4 条未验证项。演练通过后在本文 §6 回填结果，并同步 054 §9。
> 关联：[三方接入指南](third-party-oidc-logout-integration.md)、[dev 发版手册](dev-release-runbook-20261110.md)。

## 0. 前置（一次性）

```bash
# 1) 框架安装（宿主依赖 SNAPSHOT；Maven 进程用 JDK21，toolchains 自选 8/17 编译）
cd spark-iam && mvn -B -ntp -DskipTests install

# 2) 确认库内策略（应全部 CONFIRMATION_NOT_REQUIRED，master 已按裁决免确认）
mysql -h127.0.0.1 -uroot -p apollo_local_iam \
  -e "SELECT app_id, logout_confirmation_policy FROM sys_application_client_policy"

# 3) 启动授权服务器（JDK 8；**必须注入密钥目录**，缺失启动失败）
cd spark-iam-server
export APOLLO_SECURITY_KEY_DIR=$PWD/security        # 仓库根 security/（keyring 物料，不入库）
cd authorization-server
mvn spring-boot:run -Dspring-boot.run.profiles=local
# 就绪判据：/actuator/health 200，启动日志无 ERROR
# 若报 "material file is absent ... check mount and APOLLO_SECURITY_KEY_DIR" 即变量未生效

# 4) 启动前端（另一终端）
cd spark-user-web && pnpm dev    # http://localhost:3000
```

本地配套：Nacos `127.0.0.1:8848`（namespace `998b79c4-8597-47ac-851b-b459f2428ad6`）、
MySQL `127.0.0.1:3306/apollo_local_iam`、BFF 与 AS 同 JVM `:8701`、前端 Vite `:3000`。

**sid 解码小脚本**（验证退出地址里的 `id_token_hint`，下文反复使用）：

```bash
# 用法: sid.sh '<logoutUri>'
python3 - "$1" <<'PY'
import sys,base64,json,urllib.parse as u
hint=u.parse_qs(u.urlparse(sys.argv[1]).query)["id_token_hint"][0]
p=hint.split(".")[1]; p+="="*(-len(p)%4)
c=json.loads(base64.urlsafe_b64decode(p))
print("sid =",c.get("sid"),"| sub =",c.get("sub"),"| aud =",c.get("aud"))
PY
```

## 1. 场景 A：首次登录 → 免确认退出（核心，必测）

对应 054 最高优先未验证项（`5eb2ffb1` / `b0682d1`：授权阶段生成 sid，宿主同 id 建会话）。

1. **无痕窗口**打开 `http://localhost:3000/` → `/bff/login` → 本地 admin 账号登录。
2. 右上角用户菜单 → 退出登录；Network 中找 `POST /api/bff/logout-oidc`：
   - [ ] `logoutUri` 同时含 `client_id`、`id_token_hint`、`post_logout_redirect_uri`、`state`；
   - [ ] sid.sh 解码：**`sid` 非空**（首次登录必须有）。
3. 浏览器跟随跳转：**不出现确认页**，直接 302 → `/api/bff/logout-callback?state=…` → 303 → `/tenant/master/signed-out`。
4. 断言：
   - [ ] `/signed-out` 顶部 bar 正常、文案中性；
   - [ ] Cookies：`SPARK_IAM_SSO_LOCAL`、`SPARK_USER_WEB_BFF_LOCAL` 均清除；
   - [ ] `GET /api/bff/session` → 401；
   - [ ] 退出页「重新进入管理后台」→ 回登录页（不静默进控制台）。
5. AS 日志无 ERROR；日志与响应中不出现 `id_token`/`sid` 明文。

## 2. 场景 B：SSO 复用沿用 sid vs 强制重登生成新 sid

对应 P2-11 语义（`5eb2ffb1`：复用沿用、重认证强制新 sid）。

1. 登录 → 个人设置 → 会话管理 → 对当前会话**强制下线**（仅本地退出，SSO Cookie 保留）。
2. 首页「重新进入管理后台」→ 应**免密静默**登录（SSO 复用）。
3. 退出，sid.sh 解码：记 `sid = A`。
4. 重复一次「强制下线 → 静默重登 → 退出」：`sid` **仍 = A**（复用同一会话）。
5. 改走 `http://localhost:3000/api/bff/login?prompt=login&return_path=/` 强制重登（重新输密码）→ 退出 → 解码：`sid = B ≠ A`。

## 3. 场景 C：策略切回确认页（回归）

```sql
UPDATE sys_application_client_policy SET logout_confirmation_policy='CONFIRMATION_REQUIRED'
 WHERE app_id='master';
```

1. 重新登录 → 退出：**出现确认页**（hint 有效也必须确认）→「确认退出」→ 302 回调 → `/signed-out`。
2. 后退重放确认请求 → 303 回确认失效提示，不二次退出。
3. **恢复（无论成败必须执行）**：

```sql
UPDATE sys_application_client_policy SET logout_confirmation_policy='CONFIRMATION_NOT_REQUIRED'
 WHERE app_id='master';
```

## 4. 场景 D：负例（curl 直打 Provider）

```bash
# 1) 免确认 client 无 hint → 400 invalid_request，不回退确认页
curl -si 'http://127.0.0.1:8701/oauth/logout?client_id=master&post_logout_redirect_uri=http%3A%2F%2Flocalhost%3A3000%2Fapi%2Fbff%2Flogout-callback&state=x1' | head -3
# 2) 未登记回调 → 400
curl -si 'http://127.0.0.1:8701/oauth/logout?client_id=master&post_logout_redirect_uri=http%3A%2F%2Fevil.example%2Fcb&state=x2' | head -3
# 3) 伪造 hint → 400
curl -si 'http://127.0.0.1:8701/oauth/logout?client_id=master&post_logout_redirect_uri=http%3A%2F%2Flocalhost%3A3000%2Fapi%2Fbff%2Flogout-callback&state=x3&id_token_hint=aaa.bbb.ccc' | head -3
```

三例均应 `400` + JSON `error: invalid_request`，无任何跳转。

## 5. 记录与终止条件

- 每场景记录：通过/失败、sid 值（A/B）、实际落点 URL、日志异常行。
- **任一核心断言失败即停**，不继续后续场景；场景 C 的恢复 SQL 无论如何执行。
- 干扰排查：静默重登未复用会话时，确认没有多窗口共用会话；必要时清 Redis `spark_authorization` 前缀键重跑场景 B。
- 双实例（8702 共享 Redis）为可选扩展，A–D 全过后再补。

## 6. 结果回填

| 场景 | 054 未验证项 | 结果 | 日期 |
| --- | --- | --- | --- |
| A | 首次登录免确认全链路 | ☐ | |
| B | SSO 复用 / 重认证 sid 语义 | ☐ | |
| C | 策略切回确认页回归 | ☐ | |
| D | 负例失败关闭 | ☐ | |
