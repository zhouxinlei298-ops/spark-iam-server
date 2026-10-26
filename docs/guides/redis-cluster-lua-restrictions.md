# Redis 集群版 Proxy 模式 Lua 限制与本仓库合规矩阵

日期：2026-10-26
状态：2026-10-26 登录事故后按官方限制清单全量核对完成；新增/修改 Lua 脚本必须对照本文档自查。
配套规范：[redis-lua-script-management.md](redis-lua-script-management.md)（存放形式、编写范式、测试与评审清单、发布协议）。
镜像说明：本文件与 `spark-iam/docs/guides/` 下同名文件互为镜像，修改任一侧必须同步另一侧。

## 1. 环境事实

- 生产 Redis：**阿里云集群版（Proxy 模式）**；本地/演练环境多为单机实例。
- 三类只在生产暴露、单机永远复现不了的缺陷（2026-10-26 登录事故系列）：
  1. Lua 缺键返回 `false` 与字符串裸比较恒不等（类型语义）；
  2. 数字 ARGV 未手动编码，被 valueSerializer 写成类型化 JSON，整数命令报错；
  3. 代理静态校验拒绝变量 KEYS 下标（`ERR bad lua script for redis cluster ... KEYS should not be in expression`）。

## 2. 部署模式兼容矩阵（2026-10-26 核对）

| 部署模式 | 支持结论 | 依据与注意点 |
| --- | --- | --- |
| 单机 Standalone | ✅ 支持 | 全部真连接测试在单机实例验证通过；hash tag 仅成为键名一部分，无副作用 |
| Sentinel | ✅ 支持 | 数据层仍是单主，脚本行为与单机一致；主从切换后新主脚本缓存为空，EVALSHA 触发 NOSCRIPT 时 Spring 模板自动回退 EVAL 自愈 |
| 阿里云集群版 Proxy 模式（生产） | ✅ 支持（2026-10-26 修复后） | 需满足第 2 节九条限制：KEYS 字面量、多键同 tag、数字文本化等；静态校验为代理行为，本地不可复现，靠静态断言测试 + 灰度环境全链路兜底 |
| 原生 Redis Cluster / 集群版直连 | ✅ 支持 | 同 Proxy 的 hash tag 要求（无静态校验）；`SCRIPT LOAD` 不跨节点同步由 EVALSHA→EVAL 回退兜底；Java 侧多键操作由 Lettuce 集群连接按 slot 拆分 |

说明：三个「只在集群/代理暴露」的缺陷（多键跨 slot、静态 KEYS 校验、数字 ARGV 序列化）修复后，
全部脚本在单机与 cluster 模式实例（`redis-cluster-verify` 容器）上均通过真连接测试。

## 3. 阿里云 Proxy 模式 Lua 限制清单与合规结论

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

### 3.1 sparkzxl-distributed-lock 锁脚本（2026-10-26 审计改造）

spark-iam-server 生产生效的分布式锁在 sparkzxl-framework 仓 `sparkzxl-distributed-lock`，九条限制全部通过：

- 生效链路：authorization-server 直接依赖 `sparkzxl-distributed-lock-redis-starter`（无 redisson/zk 锁依赖，
  无 `primaryExecutor` 覆盖），唯一执行器 `RedisTemplateLockExecutor`——单键 SET NX PX 加锁 + GET 校验 DEL 解锁。
- 修复项：unlock 脚本改为显式缺键守卫并按约定返回 Long 1/0；此前 `get(KEYS[1])==ARGV[1]` 裸比较虽行为正确
  （false 与字符串恒不等），但隐式依赖跨类型比较，不符第 4 节范式 1。
- Long 返回值脚本经 RedisTemplate 执行时 resultSerializer 必须传 null：Spring 签名要求
  `RedisSerializer<Long>`（传字符串序列化器编译期即拒），Long 结果不经序列化器解码。
- 锁类单键脚本不加 hash tag：无 slot 约束；改键名会破坏滚动发布窗口内新旧实例互斥。
  若脚本升级为主锁+续期/计数键组合，整族必须同 tag（范式：spark-iam `RedisFlowSessionLeaseStore`）。
- RedissonLockExecutor（3.17.1）不在生产 classpath：`forceUnlock` 已改 `unlock`（防止持有检查与解锁之间
  锁过期被他人持有时强删对方的锁）；其解锁通知 pub/sub 在 Lua 外，接入阿里云 Proxy 前需灰度实测。
- 双测试与 iam 同范式：`RedisTemplateLockScriptsClusterSafetyTest`（KEYS 字面量正则锁死 + 缺键守卫 +
  禁用命令断言）与 `RedisTemplateLockExecutorRealBehaviorTest`（首次加锁/重复冲突/释放/过期重入四路径，
  cluster 容器全绿）。完整审计报告见 sparkzxl-framework 仓
  `sparkzxl-distributed-lock/docs/redis-cluster-proxy-audit-20261026.md`。

## 4. 强制编码范式（新增/修改 Lua 前必读）

1. **缺键守卫**：`GET` 缺键返回 `false`，与任何字符串比较恒为不等。需要「允许不存在」时必须写
   `local current=redis.call('GET',KEYS[n]); if current~=false and current~=ARGV[x] then return 0 end`；
   「必须存在」时用 `if not value` / `if value==false` 先行拦截。
2. **数字 ARGV 必须文本化**：传入脚本的数字一律 `String.valueOf(...)` 或手动 byte[] 十进制编码，
   禁止裸 `Long` 进模板序列化（会变类型化 JSON，`SET PX`/`PEXPIRE` 报 not an integer）。
3. **KEYS 只能字面量下标**：需要动态形状时在 Java 侧按实际键数静态展开生成脚本文本
   （范式见 `RedisAuthorizationScripts.renderCheckAndApplyScript`），由模板 EVALSHA→EVAL 自动装载。
4. **多键必须同 tag**：脚本内全部 KEYS 由同一 hash tag 派生；新键族先确定 tag 再写脚本。

## 5. 发布前验证协议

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

   框架锁模块（sparkzxl-framework 仓）同协议：
   `cd sparkzxl-framework && JAVA_HOME=<zulu-8> IAM_REAL_REDIS_HOST=127.0.0.1 IAM_REAL_REDIS_PORT=6390
   IAM_REAL_REDIS_PASSWORD=123456 mvn -pl sparkzxl-distributed-lock/sparkzxl-distributed-lock-redis-starter -am test`。

2. 灰度闸门（生产前）：先发布到与生产同类 Redis 的环境，真实浏览器完成
   密码登录 →（如启用）MFA/附加验证 → consent 提交 → 二次登录（会话轮换）→ 登出，
   全链路无 5xx 再上生产。三个已修缺陷均属「单机测试环境无法暴露」类别，此步是硬闸门。

3. 本地真 Redis 集成测试由环境变量门控：`IAM_REAL_REDIS_HOST/PORT/PASSWORD`，
   未设置时自动跳过，不阻塞无 Redis 的构建环境。
