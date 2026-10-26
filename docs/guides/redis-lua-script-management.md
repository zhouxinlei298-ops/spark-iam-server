# Redis Lua 脚本管理规范

日期：2026-10-26
配套文档：[redis-cluster-lua-restrictions.md](redis-cluster-lua-restrictions.md)（阿里云集群 Proxy 模式限制清单与合规矩阵）
适用范围：spark-iam 全部模块、spark-iam-server 内所有 Redis Lua 脚本（Java 内联常量、`.lua` 资源）、
sparkzxl-framework `sparkzxl-distributed-lock` 分布式锁脚本，以及 Java 侧多键 Redis 操作。
背景：2026-10-26 登录事故系列（四层缺陷：Lua false 类型语义、数字 ARGV 序列化、代理静态校验、静态展开 off-by-one）。
镜像说明：本文件与 `spark-iam/docs/guides/` 下同名文件互为镜像，修改任一侧必须同步另一侧。

## 1. 存放与形式

| 场景 | 形式 |
| --- | --- |
| 短脚本（≤8 行、键固定） | Java 内联 `DefaultRedisScript` 常量，与使用方同文件 |
| 长脚本 / 同族多脚本 | 独立 `.lua` 资源文件（范式：`iam-redis` PAR 模块 `ClassPathResource` 加载，一用途一文件） |
| 动态形状（键数/操作数运行期确定） | Java 侧静态展开生成脚本文本，**必须**配套静态断言 + 真连接行为测试（范式：`RedisAuthorizationScripts.renderCheckAndApplyScript`） |

禁止事项：脚本文本内拼接业务数据；绕过统一编码管线（`RedisAuthorizationScripts.encodeValue` / `StringRedisTemplate`）自行拼 ARGV。

## 2. 编写规范

以下为硬性规则，逐条对照 [限制清单](redis-cluster-lua-restrictions.md) 第 2 节：

1. **键访问**：`redis.call` 的 key 位置只能是 `KEYS[字面量]`；禁止变量/表达式下标（代理静态校验直接拒绝）。
2. **多键同 tag**：脚本内全部 KEYS 必须由同一 hash tag 派生；新增键族先定 tag 再写脚本。
3. **缺键守卫**：`GET` 缺键返回 `false`。允许不存在：`local current=redis.call('GET',KEYS[n]); if current~=false and current~=ARGV[x] then return 0 end`；必须存在：`if not value` / `if value==false` 先行拦截。
4. **数字文本化**：传入脚本的数字一律 `String.valueOf(...)` 或手动 byte[] 十进制编码；禁止裸 `Long`/`Integer` 进模板序列化。
5. **禁用命令**：Lua 内不得出现 pub/sub、`UNPACK`、跨节点命令（KEYS/SCAN/RANDOMKEY）；脚本外不得在 MULTI/EXEC 中执行脚本。
6. **返回值约定**：成功/失败用 `Long 1/0`；取值用 String（缺键返回 nil/false）；布尔用 Boolean。脚本内不返回裸表除非调用方明确按 List 解码。
7. **幂等优先**：脚本语义应允许安全重试（CAS 未命中重读重试、重复执行结果一致），调用方重试循环上限不超过 5 次。

### 2.1 解锁/持有者校验脚本范式（2026-10-26 sparkzxl-distributed-lock 改造沉淀）

- 标准形状（缺键先显式拦截 → 持有者校验 → 删除，Long 1/0）：

  ```lua
  local current=redis.call('get',KEYS[1]);
  if current==false then return 0 end;
  if current~=ARGV[1] then return 0 end;
  return redis.call('del',KEYS[1])
  ```

  禁止 `redis.call('get',KEYS[1])==ARGV[1]` 裸比较写法：缺键返回 false 时虽因跨类型比较恒不等而行为正确，
  但属隐式语义，评审按规则 3 不通过。
- Long 返回值脚本经 RedisTemplate 执行时 resultSerializer 必须传 null：Spring 签名要求
  `RedisSerializer<Long>`（传字符串序列化器编译期即拒），Long 结果不经序列化器解码。
- 锁类单键脚本不加 hash tag（无 slot 约束，改键名反而破坏滚动发布窗口互斥）；一旦升级为
  主锁+续期/计数键多键组合，整族必须同 tag（范式：`RedisFlowSessionLeaseStore.slotKey`）。
- 持有锁的执行器释放语义：非持有者/已过期持有者的释放必须被拒（上述脚本天然满足）；
  Redisson 执行器禁用 `forceUnlock` 做常规释放（不校验持有者，竞态窗口会强删他人的锁），用 `unlock`。

## 3. 测试规范（硬性要求）

新增或修改任何 Lua 脚本，必须同时具备：

1. **真连接行为测试**（类名 `*RealBehaviorTest` 或 `*RealRedisTest`，`@EnabledIfEnvironmentVariable(named="IAM_REAL_REDIS_HOST")` 门控）：
   - 在 `redis-cluster-verify` 容器（cluster 模式）上真实执行；
   - 覆盖四条路径：**首写（键不存在）、重复写（幂等）、CAS 未命中、删除/撤销**；
   - mock 测试对 Lua 运行期错误零覆盖（2026-10-26 off-by-one 事故教训），不得作为唯一依据。
2. **静态断言**：脚本中每个 `KEYS[...]` 均为字面量下标（正则锁死，范式：`RedisAuthorizationScriptsClusterSafetyTest`）。
3. 存放位置与被测脚本同模块同包；测试数据使用一次性前缀，不清理共享 Redis。

本地执行命令见第 6 节。

## 4. 评审清单（Reviewer 逐项勾选）

- [ ] KEYS 全部字面量下标，无变量/表达式？
- [ ] 多键是否同 hash tag？
- [ ] 缺键路径有守卫？「允许不存在」与「必须存在」语义用对写法？
- [ ] 数字 ARGV 是否全部文本化/手动编码？
- [ ] 有真连接行为测试？覆盖四条路径？
- [ ] 有静态断言测试？
- [ ] 对照 [限制清单](redis-cluster-lua-restrictions.md) 九条无新增违规？
- [ ] 失败路径有日志（参见 ENDPOINT_ERROR 事件与渲染器 ERROR 约定）？

## 5. 变更与发布

1. 本地闸门（提交前必须）：

   ```bash
   docker start redis-cluster-verify   # cluster 模式，宿主 6390，密码 123456
   cd spark-iam && JAVA_HOME=<zulu-8> \
     IAM_REAL_REDIS_HOST=127.0.0.1 IAM_REAL_REDIS_PORT=6390 IAM_REAL_REDIS_PASSWORD=123456 \
     mvn -pl iam-redis test
   ```

2. 脚本变更随框架 SNAPSHOT 发布，宿主重新打包后**先发与生产同类 Redis 的灰度环境**，
   真实浏览器完成：密码登录 →（如启用）附加验证 → consent 提交 → 二次登录（会话轮换）→ 登出，
   全链路无 5xx 方可上生产。
3. `EVALSHA→EVAL` 回退由 Spring 模板自动处理，无需 SCRIPT LOAD 预热；代理缓存未命中可自愈。

## 6. 排障约定

1. 新增失败路径必须落日志：端点失败由渲染器统一记（5xx 必 ERROR+堆栈）；后台任务 catch 不得静默。
2. 日志以 correlationId 串联；异常 message 允许进日志。协议响应默认仅回错误码与目录描述；
   **例外**：PAR 端点面向完成客户端认证的保密后端，校验原因按 RFC 9126 通过
   `error_description` 返回（实现见 `PushedAuthorizationRequestEndpointService`），
   使集成方日志自解释；浏览器可达的端点维持原规则。
3. 排查 Lua 类问题优先级：`IAM_REAL_REDIS_*` 指向 cluster-verify 复现 → 诊断测试打印脚本与 ARGV → 对照本文档第 2 节。

## 7. 与既有文档的关系

- 代理限制与合规矩阵：[redis-cluster-lua-restrictions.md](redis-cluster-lua-restrictions.md)
- 中间件故障演练与超时预算：[oauth-middleware-failure-drill.md](oauth-middleware-failure-drill.md)
