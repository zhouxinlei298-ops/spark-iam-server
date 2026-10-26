# Redis 集群版 Proxy 模式 Lua 限制与本仓库合规矩阵

日期：2026-10-26
状态：2026-10-26 登录事故后按官方限制清单全量核对完成；新增/修改 Lua 脚本必须对照本文档自查。
配套规范：[redis-lua-script-management.md](redis-lua-script-management.md)（存放形式、编写范式、测试与评审清单、发布协议）。

## 1. 环境事实

- 生产 Redis：**阿里云集群版（Proxy 模式）**；本地/演练环境多为单机实例。
- 三类只在生产暴露、单机永远复现不了的缺陷（2026-10-26 登录事故系列）：
  1. Lua 缺键返回 `false` 与字符串裸比较恒不等（类型语义）；
  2. 数字 ARGV 未手动编码，被 valueSerializer 写成类型化 JSON，整数命令报错；
  3. 代理静态校验拒绝变量 KEYS 下标（`ERR bad lua script for redis cluster ... KEYS should not be in expression`）。

## 2. 阿里云 Proxy 模式 Lua 限制清单与合规结论

| # | 限制 | 本仓库结论 |
| --- | --- | --- |
| 1 | 所有 key 必须经 KEYS 数组传递；`redis.call` 的 key 位置必须是 `KEYS[字面量]`，**不得用 Lua 变量或表达式替换** | 2026-10-26 修复：token `checkAndApply` 改为按实际形状静态展开（此前 `KEYS[tonumber(ARGV[p])]` 被整体拒绝）。其余全部脚本逐个核对为字面量下标；回归测试 `RedisAuthorizationScriptsClusterSafetyTest` 用正则锁定 |
| 2 | 调用必须携带 key（无键脚本直接报错） | 全部脚本 ≥1 个 KEYS；`checkAndApply` 空计划由 `RedisUnitOfWork.commitAll` 前置拦截 |
| 3 | 多键脚本所有 key 必须同 slot（同 hash tag） | 全部多键脚本同 tag：SSO `{前缀:sso}`、token `{前缀:auth}`、PAR `{hash(client+tenant)}`、flow `{sessionId}`、注册状态 `{id}`、自联邮箱 `{sha256(tenant|user)}`、TOTP `{interactionId}`、bff `{spark-iam:bff}` |
| 4 | `SCRIPT LOAD` 不保证同步到其他节点 | Spring 模板 EVALSHA 失败自动回退 EVAL，代理 缓存未命中可自愈 |
| 5 | Lua 内不支持 pub/sub 命令 | 无 |
| 6 | 不支持 `UNPACK` | 无 |
| 7 | 不支持 MULTI/EXEC 内执行 EVAL/EVALSHA/SCRIPT | 无（WATCH/MULTI 用法已全部被 Lua CAS 取代，无 SessionCallback 残留） |
| 8 | Lua 内不得执行跨节点命令（KEYS/SCAN 等） | 无；SCAN 仅在 Java 侧使用（集群感知，不在脚本内） |
| 9 | 小版本过低报 `ERR command eval not support for normal user` | 生产已能执行 EVAL（会触发静态校验），当前不受限；若报此错先升级实例小版本 |

## 3. 强制编码范式（新增/修改 Lua 前必读）

1. **缺键守卫**：`GET` 缺键返回 `false`，与任何字符串比较恒为不等。需要「允许不存在」时必须写
   `local current=redis.call('GET',KEYS[n]); if current~=false and current~=ARGV[x] then return 0 end`；
   「必须存在」时用 `if not value` / `if value==false` 先行拦截。
2. **数字 ARGV 必须文本化**：传入脚本的数字一律 `String.valueOf(...)` 或手动 byte[] 十进制编码，
   禁止裸 `Long` 进模板序列化（会变类型化 JSON，`SET PX`/`PEXPIRE` 报 not an integer）。
3. **KEYS 只能字面量下标**：需要动态形状时在 Java 侧按实际键数静态展开生成脚本文本
   （范式见 `RedisAuthorizationScripts.renderCheckAndApplyScript`），由模板 EVALSHA→EVAL 自动装载。
4. **多键必须同 tag**：脚本内全部 KEYS 由同一 hash tag 派生；新键族先确定 tag 再写脚本。

## 4. 发布前验证协议

1. 本地闸门（提交前）：

   ```bash
   docker start redis-cluster-verify   # redis:8.6.1 --cluster-enabled yes，宿主 6390，密码 123456
   cd spark-iam && JAVA_HOME=<zulu-8> \
     IAM_REAL_REDIS_HOST=127.0.0.1 IAM_REAL_REDIS_PORT=6390 IAM_REAL_REDIS_PASSWORD=123456 \
     mvn -pl iam-redis test
   ```

   首次创建容器：
   `docker run -d --name redis-cluster-verify -p 6390:6379 redis:8.6.1 redis-server --cluster-enabled yes --requirepass 123456 --cluster-announce-ip 127.0.0.1 --cluster-announce-port 6390`
   然后 `CLUSTER ADDSLOTSRANGE 0 16383` 与 `CLUSTER MEET 127.0.0.1 6379` 完成单节点组网。
   注意：本地真 Cluster 不复现代理静态校验，规则 1 的回归靠 `RedisAuthorizationScriptsClusterSafetyTest`。

2. 灰度闸门（生产前）：先发布到与生产同类 Redis 的环境，真实浏览器完成
   密码登录 →（如启用）MFA/附加验证 → consent 提交 → 二次登录（会话轮换）→ 登出，
   全链路无 5xx 再上生产。三个已修缺陷均属「单机测试环境无法暴露」类别，此步是硬闸门。

3. 本地真 Redis 集成测试由环境变量门控：`IAM_REAL_REDIS_HOST/PORT/PASSWORD`，
   未设置时自动跳过，不阻塞无 Redis 的构建环境。
