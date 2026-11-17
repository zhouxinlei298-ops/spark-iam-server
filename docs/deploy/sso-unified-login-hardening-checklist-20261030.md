# SSO 统一登录生产加固核对单（2026-10-30）

背景：统一登录拓扑评审（A=apollo-iam-server 门面 / B、C=第三方应用 / 会话家=oauth.zjnjzx.com）
后确认的配置级修复项。协议骨架无需改动；本单只覆盖配置、登记与部署核对。
关联代码批次（apollo-iam-server 仓库）：门面多值头透传加固已实施；SDK `prompt` 支持
**不在本改造清单，已移交他处实施**。
契约文档 `docs/sdk/third-party-login-api-contract.md` §7.7/§7.8 已同步。

## 1. 配置修复（生产 Nacos 窗口执行）

| # | 项 | 动作 | 键 / 位置 | 验证 |
| --- | --- | --- | --- | --- |
| 1 | SSO Cookie 补 `Secure` | `spark-iam.sso.cookie.secure: true` | Nacos（前缀 `spark-iam.sso`，框架 `IamSsoProperties`） | 登录响应头 `SPARK_IAM_SSO_PROD` 出现 `Secure`；代价=全体重登一次 |
| 2 | BFF 会话存储 Redis 化 | `storage-mode: redis` | spark-iam-server 侧 `apollo.bff.*`；apollo-iam-server 侧 `apollo.iam-server.bff.*` | 双实例分别处理 `/bff/session` 会话不丢；退路=upstream `ip_hash` |
| 3 | SSO 空闲窗口调优 | 管理端调 `tenant_sso_policy.idle_timeout_seconds`（无行则调基线 `spark-iam.sso.idle-timeout`）；建议 2 小时，绝对生命周期保持默认（≤24h ceiling） | 值自动收敛进 `spark.iam.deployment.sso.hard-limits`；策略缓存 30s + evict 钩子即时生效 | 登录响应头 Max-Age=新空闲值；闲置 <新窗口 内跨应用跳转静默 |
| 4 | 会话滑动语义（已源码确认，无需实测立项） | 框架为「滑动空闲窗口 + 绝对上限」模型：`DefaultSsoSessionService.resolve()` 按 refreshInterval 批量 touch，`SsoSessionAuthenticationFilter` 每次恢复重写 Cookie（`/*` 全路径注册）——静默复用双端续期 | — | 仅当窗口内**没有任何 OAuth 事务**发生才空闲过期；应用自身 API 调用不经过 AS，不滑动 |
| 5 | 信任客户端 `auto_approve` | 金仓 `sys_application_client.auto_approve=true`（逐个登记） | 需完全静默体验的内部信任客户端 | 首次 authorize 不弹同意页；新增 scope 仍会弹增量同意（设计语义） |

## 2. 部署核对（每次发布/换域必查）

1. **SparkIAM issuer 必须指向门面域**（如 `https://oauth.zjnjzx.com/api` 形状）：门面
   不重写 `Location`，issuer 配错时登录后 302 会把浏览器带进内网地址。验收动作=登录后抓
   302 `Location` 落在门面域。
2. 接入方域名无关性：新系统跨域接入零配置，仅需登记数据（`appId↔client_id`、
   `redirect_uri` 精确匹配、`auto_approve`、签名凭据）；跨域接入禁止 iframe 发起授权
   （`SameSite=Lax` 不携带，契约已写入）。
3. 同租户检查：新接入 `appId` 与既有静默链上的应用必须同租户，否则租户隔离使静默失效。

## 3. 已裁决事项（2026-10-30）

1. **`__Host-` Cookie 命名**：采纳生产换 `__Host-` 前缀方案。前提=该环境全站 HTTPS；
   注意 `__Host-` 一旦定名不可再改（改名=全体重登），dev/test 的 HTTP 内部域保持现名不启前缀。
2. **统一登出**：定位为「按需接入」能力（契约 §7.7），不强制第三方接入；未接入方本地登出
   行为不变。进阶 SLO（按 client 逐一 front-channel 通知）暂缓，看接入方数量再立项。
3. **静默续期框架增强**：**不立项**。框架已内建「滑动空闲窗口 + 绝对上限」双端续期
   （§1-4），体验调优只需配置空闲窗口值；SDK `prompt` 支持亦不在本清单（已移交他处）。

## 4. 未验证项（纳入部署验收）

### 4.1 authorize/interactions 端点限流（NGINX，建议随本单落地）

背景：PAR/token/introspect/revoke/userinfo 均有 Apollo 签名 + OAuth 客户端认证双重门槛，
滥用即凭据泄露信号；**匿名可打的只有浏览器面三类路由**——`/api/oauth/authorize`（打开交互）、
`/api/oauth/interactions/**`（登录提交/resume，**口令撞库面**）、`/api/public/registration/**`
（AGENTS.md 本就强制网关限流）。NGINX 边缘限流是这三者的第一道闸。

`http {}` 顶级配置：

```nginx
# 真实 IP 还原：仅当 NGINX 前面只有可信 LB/CDN 时启用，并把信任范围写死为那些网段。
# 前面直接暴露公网时必须保持注释——信任伪造的 X-Forwarded-For 等于给攻击者无限个限流桶。
# set_real_ip_from 10.0.0.0/8;
# real_ip_header X-Forwarded-For;
# real_ip_recursive on;

# 运维/联调出口白名单（命中 0 = 不计数）
geo $limited {
    default 1;
    # 203.0.113.0/24 0;   # 公司出口示例，逐个登记
}
map $limited $limit_key {
    0      "";
    1      $binary_remote_addr;
}

# 每区 10m ≈ 16 万个 IP 状态；速率按人类行为上界取值，脚本化访问会被 burst 打穿
limit_req_zone $limit_key zone=auth_authorize:10m  rate=5r/s;   # 打开交互，单用户一次登录仅 1-2 次
limit_req_zone $limit_key zone=auth_interact:10m   rate=2r/s;   # 登录提交/resume，口令试错容忍度内
limit_req_zone $limit_key zone=auth_register:10m   rate=1r/s;   # 匿名注册，最严
```

统一登录域 `server {}` 内，在既有 proxy_pass 前插入 `limit_req` 两行（其余转发配置不动）：

```nginx
location = /api/oauth/authorize {
    limit_req zone=auth_authorize burst=20 nodelay;
    limit_req_status 429;
    proxy_pass http://apollo_iam_upstream;
}
location ~ ^/api/oauth/interactions/ {
    limit_req zone=auth_interact burst=10 nodelay;
    limit_req_status 429;
    proxy_pass http://apollo_iam_upstream;
}
location ~ ^/api/public/registration/ {
    limit_req zone=auth_register burst=5 nodelay;
    limit_req_status 429;
    proxy_pass http://apollo_iam_upstream;
}
```

边界说明：

1. **不限流范围**：`/api/bff/**`（BFF 会话 Cookie 已是门槛）、机器端点（签名门槛）、
   交互前端静态资源、健康检查——限了会误伤；
2. 双实例 upstream 不受影响（计数在 NGINX 边缘，与后端实例数无关）；
3. `429` 对浏览器表现为交互页加载失败，属可接受降级；如需友好提示可在同 location 加
   `error_page 429 /429.json` 并返回固定 JSON；
4. 真实多用户共享出口（大企业 NAT）可能误伤：先观察 `$request_time`/429 日志再调
   `rate`/`burst`，白名单逐个登记出口网段；
5. 口令撞库的精细防御（按账号维度锁定、验证码挑战）在应用侧风控，NGINX 这层只做
   粗粒度 IP 闸门——两层不互相替代。

验收：白名单外对 authorize 连发 25 个请求（>burst=20）应从第 21 个起收到 429；
白名单出口 IP 同样连发不受影响；正常人工登录全程无 429。

### 4.2 其余未验证项

- NGINX 层 HSTS 与 TLS 配置（HTTPS 全站后建议 `Strict-Transport-Security: max-age=31536000; includeSubDomains`，与 `__Host-` cookie 前缀互为前提）；
- AS 会话 Redis 键 TTL 清理策略与容量（`spark_authorization:oauth:sso-session:*` 键随滑动续期被重写，确认 TTL 语义与内存水位）。
