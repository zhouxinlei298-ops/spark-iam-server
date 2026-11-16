# fastjson → Jackson 迁移方案（第一方代码清零 + 依赖隔离 + 哈希配套重算）

- 编号：**057**（2026-11-15 开工自 pending 0015 移入主目录；原计划重编号 056 已被 2026-11-15 改名专项占用，顺延为 057）
- 日期：2026-11-14
- 状态：**已实施（2026-11-15 本地全绿；Nexus 发布与 dev 真机演练待发版窗，见 §11.3/§11.4）；同日用户裁决收窄范围——框架层（sparkzxl-framework）fastjson 终态保留不宜动，清零范围收敛为 spark-iam-server / spark-iam / spark-data-protection 三仓第一方代码，框架侧改动已回退（§11.5）**
- 修订：2026-11-14 分析定稿（本文档即分析产物的计划化落位）；同日补充：**盘点扩四仓**（+apollo-data-protection，§1.2/M1b/§4/§7），**包名口径以 [056 改名计划](056-spark-layer-rename-plan-20261114.md) 落地后为准**（裁决点 D5）；2026-11-15 开工重编号 056→057、包名按 056 落地后的新根 `com.github.sparkzxl` 执行
- 范围：spark-iam-server（宿主，主战场）、spark-iam（框架仓）、sparkzxl-framework（基座仓）、apollo-data-protection（2026-11-14 补盘，1 文件）；apollo-gateway-server 为旁支另行处理。

> 核心结论：**运行时默认 JSON 引擎早已是 Jackson**（`JsonUtils` fallback Jackson→fastjson→gson、`RedisObjectSerializer` 已是 Jackson、HTTP=Spring MVC Jackson、Dubbo=hessian2），fastjson 仅剩代码内直接工具调用；迁移性质是「清尾 + 防回流」，不是「换引擎」。真正的硬点只有两个：① flow content_hash 算法变更需配套重算（§5）；② JustAuth 传递依赖无法移除、只能钉版隔离（§6.3）。

## 1. 背景与实证

### 1.1 依赖来源链（fastjson 为什么在 classpath 上）

```
sparkzxl-dependencies (BOM, pom.xml:65)  →  fastjson.version = 1.2.83
  ├── sparkzxl-core (pom.xml:59 直接声明)          ← 第一方主要来源
  ├── sparkzxl-sms-starter (pom.xml:45 直接声明)
  └── apollo-gateway-server (自声明 1.2.83，旁支)
JustAuth 1.16.7 (spark-iam/pom.xml:55)  →  传递依赖 fastjson 1.x（硬依赖，不可 exclude）
```

1.2.83 是 1.x 最后一版（已修 CVE-2022-25845 autoType 绕过）；1.x 已停更，后继为 fastjson2。第一方全面依赖 Jackson 后，fastjson 的终态定位 = **仅供 JustAuth 的被隔离传递依赖 + BOM 钉版**。

### 1.2 使用面盘点（2026-11-14 grep 全量核对）

| 仓库 | main / test 文件数 | import 计数 | 性质 |
| --- | --- | --- | --- |
| spark-iam-server | 41 / 12 | 65 | 实体回显字段、快照模型、Dubbo 实现内部包壳、flow 哈希、目录/沙盒加载、可观测性、telemetry outbox |
| sparkzxl-framework | 23 / 0 | 57 | `json/impl/fastjson` 整个实现包 + 日期序列化器族、Excel、SMS、log、feign、gateway-plugin 散点 |
| spark-iam | 2 / 4 | 7 | 仅 justauth 模块：解析 JustAuth source 响应 |
| apollo-data-protection | 1 / 0 | 1 | sdk 的 `JsonProtectionDescriptorLoader`（descriptor 配置加载）；[056 改名](056-spark-layer-rename-plan-20261114.md) 已先行，该文件已在新包根 |
| apollo-gateway-server（旁支） | 11 / — | 16 | 独立仓、自声明版本，不在本计划范围 |
| spark-workflow / spark-config-refresh / spark-signature | 0 | 0 | 干净 |

fastjson API 形态分布（三仓合计）：`JSONObject` 41 + `JSON` 38 + `JSONArray` 10 —— 全部是简单工具调用；`ObjectDeserializer` 10 + `ObjectSerializer` 9 + `SerializeWriter/JSONSerializer/DefaultJSONParser` 各 4 —— **全部位于 sparkzxl-core `json/impl/fastjson` 包内**（随整包删除，§4 M3）；`TypeReference` 2、`SerializerFeature.MapSortField` 1（content_hash，§5）、`ParserConfig` 1（同包内）。`@JSONField` 注解全工作区 **零使用**。

### 1.3 已是 Jackson 的路径（最大风险区实为空）

| 路径 | 证据 |
| --- | --- |
| `JsonUtils.getJson()` JSON SPI | fallback 顺序 Jackson→fastjson→gson（`sparkzxl-core/json/JsonUtils.java:53-62`）；`spring.json-framework.prefer` 全工作区未设置 → 运行时已走 `JacksonImpl`；`impl/jackson/JacksonImpl` 与 fastjson 实现同接口并存 |
| Redis 序列化 | `RedisObjectSerializer` 已是 Jackson（`Jackson2JsonRedisSerializer` + WRAPPER_ARRAY typing）；4 个缓存载荷契约测试（`FlowGraphCachePayloadTest` 等）全部围绕 Jackson |
| HTTP 线上契约 | Spring MVC Jackson，与 fastjson 无关 |
| Dubbo wire | hessian2，与 JSON 库无关 |

### 1.4 API 面零污染证据

- 实体 `User/Organization/Menu/Station/Role` 的 `customData` 全部是 `@TableField(exist = false)` 回显字段（非 JSON 列映射，仅 `new JSONObject(dataMap)` 内存包壳）。
- Dubbo API 签名（`integrations` 模块）**零 fastjson 类型**：`UserAdministrationOperationsDubboImpl:278/297/371` 只是把 `Map` 包成 JSONObject 填实体，消费方无感。
- MyBatis 回显 `EchoServiceImpl.OBJECT_TYPES` 同时含 fastjson 类型名与 `MAP_TYPE_NAME` → 实体字段换成 `Map` 后回显不受影响。

## 2. 目标与非目标

**目标**

1. 第一方三仓（server / spark-iam / sparkzxl-framework）源码 `com.alibaba.fastjson` import 清零。
2. BOM 收敛：fastjson 从直接声明降级为仅 JustAuth 传递，版本钉死 1.2.83。
3. content_hash 算法切换的配套重算闭环（dev 演练 → 发版单动作）。
4. ArchUnit 守卫防回流（server + sparkzxl-framework 两仓）。

**非目标**

- 不迁移 JustAuth 内部 fastjson（第三方库，fork 不划算）。
- 不升级 fastjson2（JustAuth 1.x 绑定 fastjson 1.x，升级即断）。
- 不动 `impl/gson`（GsonImpl 保留为 SPI 备胎，见裁决点 D2）。
- 不改任何 HTTP/Dubbo 线上契约（迁移前后 wire 输出不变）。

## 3. 行为差异与回归清单（替换调用点时逐条过）

| # | 差异 | 影响面 | 处置 |
| --- | --- | --- | --- |
| 1 | fastjson 默认不输出 null 字段，Jackson 默认输出 | 持久化 JSON 文本（SMS template_param、catalog 沙盒 JSON、outbox 载荷）与日志；HTTP 无影响（早已 Jackson） | 逐点确认；如需对齐可对目标 mapper 配 NON_NULL，但默认建议接受 Jackson 语义（显式比隐式好） |
| 2 | 日期格式：fastjson `yyyy-MM-dd HH:mm:ss` 风格 vs 框架 Jackson profile（ISO，已禁 WRITE_DATES_AS_TIMESTAMPS） | 含日期对象的 toJSONString 点（outbox 载荷、日志） | 接受 ISO；存量文本仍可被 Jackson 解析 |
| 3 | 循环引用：fastjson 有 `$ref`，Jackson 直接抛异常 | 迁移前确认无循环引用对象进 toJSONString | 存量调用点均为 Map/DTO，未发现循环引用；替换时留意 |
| 4 | 注解完备性：此前由 fastjson 序列化的类换 Jackson 前需审计注解 | immutable 载荷类尤甚（`CompletionPayload` 只写 `@JsonCreator` 漏 `@JsonProperty` 静默写 `{}` 的前科） | 每个替换点列出实际类型清单，逐类确认 Jackson 注解；回归用生产同款 mapper |
| 5 | 解析严格性：Jackson 比 fastjson 严格 | parse 点输入均为自产 JSON 或标准第三方响应（钉钉） | 风险可忽略；钉钉 source 响应为标准 JSON |

存量数据兼容：DB 中 fastjson 写入的 JSON 文本（flow 配置、outbox 载荷、沙盒）均为标准 JSON，Jackson 反向读取无障碍；写入侧切换后新旧格式共存无害。

## 4. 实施顺序与里程碑

### M0 守卫先行（冻结存量）

两仓各加一条架构测试，禁止新增 fastjson import（先加守卫再动存量，防止并行开发回灌）：

- spark-iam-server：`com.github.sparkzxl.oauth.architecture` 新增 `NoFastjsonDependencyArchitectureTest`，规则 = `noClasses().that().resideInAPackage("com.github.sparkzxl..").should().dependOnClassesThat().resideInAPackage("com.alibaba.fastjson..")`（豁免：无；056 改名已先行，守卫所在包与规则包名按新根书写）。
- sparkzxl-framework：`com.github.sparkzxl..` 同规则；M3 完成前对 `com.github.sparkzxl.core.json.impl.fastjson..` 内部豁免（整包待删，删完移除豁免）。

### M1 spark-iam-server（41 main + 12 test，主战场）

通用替换映射：

| fastjson | Jackson 替代 |
| --- | --- |
| `JSON.toJSONString(x)` | `objectMapper.writeValueAsString` / `JsonUtils.getJson().toJson` |
| `JSON.parseObject(s, T.class)` | `objectMapper.readValue` |
| `JSON.parseObject(s)` 动态导航 | `objectMapper.readTree` → `JsonNode` |
| `JSONObject` 字段（实体/VO/DTO/快照模型） | `LinkedHashMap<String,Object>` 或 `JsonNode` |
| `JSON.parseArray(s, T.class)` / `JSONArray` | `objectMapper.readValue(s, new TypeReference<List<T>>(){})` |

main 代码落点（按包分组，ref 数为 grep 计数）：

| 包/文件 | refs | 变更要点 |
| --- | --- | --- |
| `principal/infrastructure/entity/`（User/Organization/Menu/Station/Role） | 各 2 | `customData` 字段 `JSONObject` → `LinkedHashMap<String,Object>`（回显字段，`exist=false`） |
| `principal/infrastructure/repository/*AttributeRepositoryImpl`（5 个） | 各 2 | `new JSONObject(dataMap)` → 直接 `new LinkedHashMap<>(dataMap)` |
| `principal/domain/model/`（LoginUserInfo、MemberSnapshot、Role/Station/EnterpriseMembershipSnapshot） | 1~5 | 同上类型替换；这些模型走 RedisObjectSerializer(Jackson) 与 Dubbo，wire 不变 |
| `principal/application/model/UserDetailInfo`、`application/service/`（ExtendedAttribute/User/Menu/SocialUserProfileSnapshotFactory/TenantBootstrapPlanLoader） | 2~6 | `JsonUtils.getJson()` 或注入 mapper；TenantBootstrapPlanLoader 为 readTree 点 |
| `principal/interfaces/operations/UserAdministrationOperationsDubboImpl`、`OrganizationAdministrationOperationsDubboImpl` | 3~4 | `new JSONObject(command.getCustomData())` → `new LinkedHashMap<>(…)`；Dubbo API 模块零改动 |
| `shared/domain/model/{vo,dto,bo}/`（CustomVO/CustomDTO/RoleInfo/OrganizationInfo/StationInfo） | 各 2 | 字段类型替换；HTTP( Jackson)/Dubbo(hessian) 输出不变 |
| `platform/application/service/FlowContentHashCalculator` | 1 | **唯一非机械点**：`SerializerFeature.MapSortField` → `ORDER_MAP_ENTRIES_BY_KEYS`，§5 配套重算 |
| `platform/{application,infrastructure}/…`（PlatformFlowAdministrationService、FlowEventOutboxPublisher/Poller、DatabaseVersionedFlowCatalog、FlowResolutionCache） | 1~2 | 机械替换；DB 存量 flow 配置 JSON 可被 Jackson 读取 |
| `iam/telemetry/application/service/SecurityAuditOutbox{Publisher,DeliveryService}` | 1~3 | 机械替换；outbox 存量载荷可读取 |
| `iam/authorization/infrastructure/security/AuthenticatedIdentitySnapshotMapper` | 1 | 机械替换 |
| `bootstrap/config/IamObservabilityConfiguration` | 1 | 机械替换（事件载荷日志） |
| `data-protection-adapter/…/ClassPathProtectionCatalogLoader` | 3 | classpath 沙盒目录 JSON 解析 → readTree |

test 代码（12 文件）随主代码同批迁移；4 个缓存载荷契约测试本身围绕 Jackson、不动。

### M1b apollo-data-protection（1 文件，2026-11-14 补盘）

- `apollo-data-protection-sdk/.../descriptor/config/JsonProtectionDescriptorLoader.java`：机械替换（descriptor 配置 JSON 解析）。
- [056 改名](056-spark-layer-rename-plan-20261114.md) 已先行，该文件包根已是新根，随本里程碑直接替换；守卫可选（量级 1 文件，随 056 落地后统一加）。

### M2 spark-iam（6 文件）

- `DefaultJustAuthUserProfileExtractor` / `DingTalkUserProfileExtractor`（main）：fastjson 解析 JustAuth source 响应 → `objectMapper.readTree`。钉钉响应为标准 JSON（§3-5）。
- 4 个测试文件同批迁移。
- JustAuth 1.16.7 自身传递依赖不动（§6.3）。

### M3 sparkzxl-framework（23 文件）

> ※ **2026-11-15 用户裁决：本章框架层改动已全部回退**（`revert 255a97da` + 守卫口径 `204ae1ef`）——框架层涉及下游引用面与信创改造，不宜动；fastjson 在基座层终态保留（含 pom 直接声明与 BOM 钉版），057 的清零范围收窄为 spark-iam-server / spark-iam / spark-data-protection 三仓第一方代码。保留的框架侧改动仅 M0：守卫（豁免口径改终态）+ Excel 两处仓内等价替换 + 测试基础设施。见 §11.5。

| 落点 | 处置 |
| --- | --- |
| `sparkzxl-core/json/impl/fastjson/`（FastJsonImpl、FastJsonSerializer、日期 serializer 族 4 + codec 族 4） | **整包删除**——`impl/jackson/JacksonImpl` 已覆盖同一 `JSON` 接口且是运行时默认；`JsonUtils` 移除 fastjson 分支 |
| `sparkzxl-core/util/ExcelUtils.java:109` | 单点 toJSONString（错误输出）→ Jackson |
| `sparkzxl-core/service/ExcelListener.java` | 机械替换 |
| `sparkzxl-core/util/StrPool.java:116-117` fastjson 类型名常量 + `sparkzxl-mybatis-starter/echo/core/EchoServiceImpl.OBJECT_TYPES` | 常量清理，OBJECT_TYPES 保留 `MAP_TYPE_NAME`（裁决点 D3） |
| `sparkzxl-sms-starter/AliYunSmsExecutor.java:49` | 机械替换；sparkzxl-sms-starter pom 删除直接声明 |
| `sparkzxl-log-starter/DefaultOptLogVariablesHandler`、`sparkzxl-rpc/sparkzxl-feign-core/FeignAlarmFallbackAspect` | 机械替换 |
| `sparkzxl-gateway-plugin-core`（7 文件） | 机械替换；apollo-gateway-server 旁支联动见 §8.3 |
| `sparkzxl-cache-starter` | **零改动**——RedisObjectSerializer 已是 Jackson（§1.3） |

### M4 依赖收敛与 BOM 终态

> ※ **同随 2026-11-15 用户裁决回退**：sparkzxl-core / sparkzxl-sms-starter pom 的 fastjson 直接声明恢复原样，BOM 钉版 1.2.83 保留（原本就存在，未加注释）；下游 apollo-workflow 迁移不再是编译硬前置（其提交保留，属等价改进）。server 守卫主体收窄至本仓包根，见 §11.5。

1. `sparkzxl-core`、`sparkzxl-sms-starter`、`apollo-gateway-server` pom 删除 fastjson 直接声明。
2. `sparkzxl-dependencies` BOM 保留 `fastjson.version=1.2.83` dependencyManagement（钉死 JustAuth 传递版本，防上游漂移），注释注明「仅 JustAuth 传递所需，禁止第一方使用」。
3. M0 的 framework 仓豁免移除；全工作区 `grep -r "com.alibaba.fastjson" --include="*.java"`（第一方四仓：server / spark-iam / sparkzxl-framework / apollo-data-protection）应归零（JustAuth jar 内部除外）。
4. **下游联动警告**：work-apollo 存在「用 fastjson 但 pom 未声明、靠 sparkzxl-core 传递」的仓（已证实 apollo-workflow `AbstractJsonListTypeHandler`，§8.4）；执行本项前必须先迁移该文件（15 分钟级，Jackson 读存量 JSON 列无障碍）或由该仓自行补声明，否则下游编译失败。phoenix-framework 链（phoenix-core 声明 fastjson）不受本项影响。

## 5. content_hash 迁移设计（唯一非机械点）

### 5.1 影响链

`FlowContentHashCalculator:165`（`JSON.toJSONString(sorted, MapSortField)`）→ 发布时落库 `content_hash`（`PlatformFlowAdministrationService:593-599`）→ outbox 事件携带 → `FlowContentHashRecalculationService` 重算-比对（`:175/:207/:259/:276`）。

### 5.2 方案（默认 D1-A）

1. 计算改 Jackson：`TreeMap` 排序保留 + `objectMapper.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)` 序列化（同仓先例 `OssSnapshotCodec:83`）。
2. 切换后所有存量 hash 与新算法不一致——这是**预期内**的，不逐条修补，而是用现成 `FlowContentHashRecalculationService` 以 `apply=true` 跑一次全量重算（CAS 条件更新 + 审计 entries 已内建，并发发布安全）。
3. 时机：dev 真机先演练（切换 → recalculation apply → 结果 mismatched=更新数、二次跑 mismatched=0 收敛验证）→ 生产发版单加一条「部署后执行 flow content_hash 重算」操作项（与 scope 缓存 DEL 清单同级别的发版配套）。
4. 下游：outbox 事件消费方若按 hash 判变更加上重算后基线一致；平台/租户 flow 定义在切换与重算之间不跨发布窗口。

### 5.3 备选方案（D1-B，默认否决）

哈希计算点单独保留 fastjson 隔离为「协议性序列化」。代价：fastjson 永久第一方残留、M0 守卫需永久豁免、双引擎心智负担。否决理由：重算工具已存在且经过设计（CAS+审计），迁移成本一次性且可控。

## 6. 守卫与依赖设计

### 6.1 ArchUnit 规则（见 M0）

server 侧放 `com.github.sparkzxl.oauth.architecture`（现有 60+ 架构测试同包，命名对齐 `*ArchitectureTest`）。

### 6.2 为什么不用 maven-enforcer bannedDependencies

fastjson 经 JustAuth 传递进入 classpath，enforcer 会在依赖树层面误伤（除非精确豁免 JustAuth 路径，规则脆）；ArchUnit 语义是「第一方代码不得依赖」，与目标精确对齐。M4 后可叠加 enforcer 禁止**直接声明** fastjson 坐标（裁决点 D4）。

### 6.3 JustAuth 传递依赖终态

- JustAuth 1.16.7 硬依赖 fastjson 1.x：不可 exclude、不可升级 fastjson2。
- BOM `dependencyManagement` 钉 1.2.83 是唯一防线（JustAuth 声明的旧版本会被 BOM 强制对齐）。
- 残余暴露面 = JustAuth 内部对钉钉/微信等第三方响应的解析（其自身代码），与本迁移无关；autoType 在 1.2.83 默认安全模式 + 未开启 autoTypeSupport，无可达利用面。

## 7. 验收标准

| # | 验收项 | 判据 |
| --- | --- | --- |
| 1 | 第一方 import 清零 | 四仓 `grep -r "com\.alibaba\.fastjson" --include="*.java"` = 0 |
| 2 | server 全量测试 | `mvn test` 全绿（现基线 2328+，含新增守卫测试） |
| 3 | framework 全量测试 | spark-iam 仓 + sparkzxl-framework 全量绿 |
| 4 | flow 哈希重算演练（dev 真机） | recalculation apply 首轮 mismatched=更新数，二轮 mismatched=0；发布/执行链回归正常 |
| 5 | 社交登录回归 | 钉钉（新版 API）登录 → 用户资料提取正常 |
| 6 | SMS 回归 | 发送 + 记录 template_param 落库正常 |
| 7 | 管理台回归 | 用户/组织/菜单/岗位/角色列表回显（customData 回显字段）正常；数据保护目录加载正常 |
| 8 | telemetry/outbox 回归 | 审计 outbox 发布与投递正常（含存量行可读） |

## 8. 影响面盘点（已核对）

### 8.1 Dubbo 消费方（work-apollo apollo-iam-server 等）

**零影响**：Dubbo API 签名（integrations 模块）零 fastjson 类型；wire = hessian2；实现侧的 `new JSONObject(map)` 仅内部包壳。消费方无感知、无发版联动。

### 8.2 spark-user-web

**零影响**：HTTP 契约由 Spring MVC Jackson 产生，迁移前后 wire 输出不变（`customData` 字段从 fastjson JSONObject 换成 LinkedHashMap，JSON 输出同构）。

### 8.3 apollo-gateway-server（旁支）

同 BOM 生态、11 文件自声明 fastjson。不阻塞本计划；建议随本计划完成后另行小单迁移（sparkzxl-gateway-plugin-core 的 7 文件在 M3 已顺手处理，宿主侧 4 文件遗留）。

### 8.4 work-apollo 侧（不在范围，2026-11-14 补充盘点）

| 仓 | 文件数 | 用法 | 与本计划关系 |
| --- | --- | --- | --- |
| apollo-workflow | 1 | `AbstractJsonListTypeHandler`（MyBatis JSON 列 TypeHandler，`JSON.parseArray`，另 import sparkzxl-core `JsonUtils`） | **M4 联动（§6 M4 警告）**：依赖 sparkzxl starter 链且 pom 未声明 fastjson，sparkzxl-core 删直接声明后该文件编译失败 |
| apollo-gateway（旧网关，冻结） | 8 | 全部 `JSON.toJSONString` 错误响应渲染（exception/strategy 七件套 + ReactorHttpHelper，与 sparkzxl-gateway-plugin-core 同构）+ SwaggerResourceConfig | 不在范围：仓已冻结新能力，不立项；替换属半小时级机械活，随统一收尾顺手处理 |
| work-apollo 全景 | ~260（dataflow/report 各 65、expert 42、user-center 39、auth 19、quota 16、purchase 14…） | phoenix-framework 18 文件，结构与 sparkzxl-core 镜像（同样的 `impl/fastjson` 包 + 日期 serializer/codec 族） | 独立专项（量级与 spark 侧相当），不混入本计划；届时可复用 §4 替换映射表与 M0 守卫规则 |

## 9. 裁决点（默认已定，均可翻转）

| # | 裁决点 | 默认 | 备选 |
| --- | --- | --- | --- |
| D1 | content_hash 算法切换 | **A：切换 + recalculation apply 全量重算**（§5.2） | B：哈希点保留 fastjson 隔离（§5.3，否决理由已述） |
| D2 | `impl/gson` GsonImpl 去留 | 保留（SPI 备胎，零维护成本） | 一并删除（三选一变单选，更彻底） |
| D3 | `StrPool` fastjson 类型名常量 | 清理 + `EchoServiceImpl.OBJECT_TYPES` 收窄为 `MAP_TYPE_NAME` | 保留死常量（无风险但留噪音） |
| D4 | enforcer 是否叠加 | M4 后叠加「禁止直接声明 fastjson 坐标」 | 仅 ArchUnit + grep |
| D5 | `JacksonImpl.objectMapper` 包私有字段暴露（RedisObjectSerializer 构造器依赖） | 保持现状（既有设计，不在本计划范围） | 收敛为工厂方法（另案） |

## 10. 工作量估计

| 里程碑 | 文件数 | 估时 |
| --- | --- | --- |
| M0 守卫 | 2 测试类 | 0.5 人日 |
| M1 server | 41 main + 12 test + 哈希配套 | 1~1.5 人日（绝大多数机械替换；哈希切换 + dev 演练占 0.5） |
| M1b apollo-data-protection | 1 | 随 M1 同批（机械替换） |
| M2 spark-iam | 6 | 0.5 人日（含社交登录真机回归） |
| M3 framework | 23（含整包删除） | 0.5~1 人日 |
| M4 收敛 | pom/README | 0.25 人日 |
| **合计** | ~81 文件 | **2.5~4 人日**（不含发版窗口与生产重算执行） |

## 11. 实施记录

### 11.1 里程碑台账（2026-11-15 本地完成；Nexus 发布与 dev 真机演练待发版窗）

| 日期 | 里程碑 | 提交/验证 | 备注 |
| --- | --- | --- | --- |
| 2026-11-15 | 文档 | 3a33ba7：057 开工自 pending 0015 移入主目录重编号，双 README 索引与 056 交叉链接同步 | 056 编号已被改名专项占用，顺延为 057 |
| 2026-11-15 | M0 server | 70d9ea0：`NoFastjsonDependencyArchitectureTest`（FreezingArchRule 冻结存量 + store 提交） | 执行偏差见 11.2-① |
| 2026-11-15 | M0 framework | da33baa7：sparkzxl-core 守卫 + 首套测试基础设施（junit5/archunit/surefire）+ ExcelListener/ExcelUtils 两处提前清理 | 待删包豁免随 M3 移除 |
| 2026-11-15 | M1 server | fb49e87：41 main + 12 test 全部替换 + 守卫终态（删冻结 store 转绝对） | 替换口径见 11.2-③④；全量 2329 绿 |
| 2026-11-15 | M1b data-protection | bfe8d80：JsonProtectionDescriptorLoader → readTree | 非数组配置显式抛异常（原隐式失败） |
| 2026-11-15 | M2 spark-iam | a6c8d860：justauth main 2 文件 Map 化 + 测试 4 文件反射桥接（JustAuthRawUserInfoBridge） | §6.3 API 边界处置见 11.2-⑤ |
| 2026-11-15 | M3 framework | 2923efc0（与 M4 同批）：json/impl/fastjson 整包删除（-662 行）+ 散点 9 文件 + StrPool/EchoServiceImpl 收窄（D3）+ 守卫豁免移除 | 全量 mvn test 绿 |
| 2026-11-15 | M4 收敛 | 2923efc0 内：sparkzxl-core/sms-starter pom 删直接声明，BOM 1.2.83 保留并注释「仅 JustAuth 传递所需」；server 侧删冻结 store + 守卫绝对化（justauth 包永久豁免）；下游 apollo-workflow `AbstractJsonListTypeHandler` 先行迁移（5439a1c，feat-middleware-upgrade 分支） | 下游硬前置已消解 |
| 2026-11-15 | 验收 | §7：1 ✓（import 归零，口径见 11.3）· 2 ✓（server 2329 全绿含守卫；framework/spark-iam/data-protection 全量绿；apollo-workflow 编译绿）· 3/4/5/6 待 dev 真机（11.4） | 环境注记见 11.2-⑧ |
| 2026-11-15 | **范围裁决回退** | framework `255a97da`（revert 2923efc0）+ `204ae1ef`（守卫口径终态化）；server 守卫主体收窄（随全量复验提交） | **用户裁决：框架层不宜动**（§11.5）|

### 11.2 执行决策与偏差记录

1. **M0 server 守卫改用 FreezingArchRule**：计划「豁免：无」的绝对规则会让 M0 基线红（存量 41+12 + classpath 框架 jar 均违规）。freeze（`archunit_store/` 入库、`allowStoreCreation` 生成后关回 false 防误删静默失效、`writable=true` 随烧减自动裁剪）精确实现「禁止新增、先合入再动存量」的本意，M4 删 store 后转绝对。
2. **M0 framework 守卫**：sparkzxl-core 首次引入测试基础设施；ExcelListener/ExcelUtils 两处属 2 行机械替换，随 M0 提前清理使守卫绿（仅保留待删包豁免）。
3. **M1 替换工具口径**：主用 `JsonUtils.getJson()` SPI（运行时默认已是 JacksonImpl，§1.3；零构造器扰动——server 测试大量手动构造服务，注入 ObjectMapper 会破坏既有构造点）；写侧空 Map 差异逐点核实（outbox payload 非空守卫、flow config 空 Map→NULL 与读侧空守卫等价）；FlowContentHashCalculator 为唯一例外（独立静态 `ObjectMapper` + `ORDER_MAP_ENTRIES_BY_KEYS`，OssSnapshotCodec 先例，TreeMap 排序保留双保险）。
4. **实体回显字段声明 `Map<String,Object>`**：echo 的 isBaseType 按 `field.getType().getName()` 精确匹配，`java.util.Map` 命中 MAP_TYPE_NAME（LinkedHashMap 实例不命中）；D3 收窄（OBJECT_TYPES = {MAP_TYPE_NAME}）同步落地，收窄前已核实 sparkzxl-mybatis 直接消费方（apollo-iam-server iam-business）无 fastjson 类型字段，apollo-auth 等走 phoenix-framework 镜像 echo 不受影响。快照深拷贝（Role/StationMembershipSnapshot 构造器+getter）用 Jackson `convertValue` 保嵌套隔离语义（MembershipQueryAdapterTest 断言锚定）。
5. **JustAuth API 边界（§6.3 终态）**：`AuthUser.getRawUserInfo()` 返回类型与 builder `rawUserInfo(...)` 参数均为 fastjson JSONObject（钉死不可 exclude）。main 以 `Map<String,Object>` 接口接收实现 import 清零（依赖仅存于 API 边界）；测试经 `JustAuthRawUserInfoBridge` 反射 `setRawUserInfo` 回填，测试源码同样零 import。~~M4 守卫对 `com.github.sparkzxl.iam.social.justauth..` 永久豁免~~（11.5 范围收窄后主体不再覆盖 spark-iam jar，该豁免取消）。
6. **M4 下游**：apollo-workflow 写侧 `JSON.toJSONString` → JsonUtils（读侧原本已是 JsonUtils）；工作流仓其余 fastjson 用法（旧 apollo-gateway 8 文件等）不在范围。
7. **验收 1 口径**：按 §2 目标 1 原文「import 清零」执行；~~四仓~~ **三仓（11.5 收窄后）** `grep 'import com.alibaba.fastjson'` = 0；全量字面残留均非使用——两仓守卫规则字符串、AdministrationApiPackageMigrationTest 禁用前缀列表（1，守卫配置）、JustAuthRawUserInfoBridge 反射类型字符串（1，API 隔离）。
8. **环境注记**：本地仓库陈旧 SNAPSHOT jar 曾造成守卫误报与 `iam-redis-spring-boot-autoconfigure` POM invalid 链（M0 store 裁剪后被旧 jar 复活为「新增」）——重装 server/spark-iam/sparkzxl-framework/spark-data-protection 全量制品后消解；spark-iam Boot3 线模块测试需 JDK17（存量口径，与本迁移无关）；framework 子目录单独构建需 `-Dcheckstyle.skip`（suppressions 相对根仓）。

### 11.3 dev 真机演练清单（发版窗执行；11.3-1 于 2026-11-16 按工具实际机制修正——「部署后调 apply」不可行，见下）

1. **flow content_hash 重算（§5.2，唯一非机械点配套）——停服维护窗口模式**：
   `flowConfigurationValidator` 在 Bean 创建阶段解析默认 Flow，存量 hash 全量失配时**新版本无法直接启动**（006 退役 action 列时的同款鸡生蛋问题）。正确顺序为「停旧服 → 工具重算 → 启新版」，工具为 `bootstrap/flowhash/FlowContentHashTool`（CommandLineRunner，`-Dapollo.flow.content-hash.tool=report|apply` 激活，激活时 `FlowStartupValidationSkipPostProcessor` 自动跳过启动期校验，跑完自动退出）：
   - ① 停旧版本 spark-iam-server；
   - ② 新构建以 `-Dapollo.flow.content-hash.tool=report` 启动：只读预演，输出全量 mismatched 报告后自动退出（预期 mismatched = 平台默认 + 各租户已发布 flow 总数）；
   - ③ 新构建以 `-Dapollo.flow.content-hash.tool=apply` 启动：全量重算落库（CAS 条件更新 + 审计内建）后自动退出；
   - ③′ **purge 轮**：新构建以 `-Dspark.iam.cache.purge-all=true` 启动——`StaleCachePurgeRunner`（复用 `/admin/application-cache` 对应的 `PlatformCacheService.clearByKey` SCAN+UNLINK 能力，集群路由由 Spring 模板处理，**无需运维执行 Redis 命令**）按配置声明的模式清单一次性失效全部旧缓存后退出。**失效范围由配置声明**（Nacos `redis.yaml` 或启动参数，一处声明、新增缓存族零代码变更）：
     ```yaml
     spark:
       iam:
         cache:
           purge-all: true                # 发版窗临时开启，验证通过后移除
           purge-patterns:                # 需要清理的缓存模式清单
             - spark_authorization:*      # 0016 旧包名 Jackson typing 序列化值 + 管理面缓存全族
             - spark-iam:flow:*           # 旧 definitionHash 指针/负/版本/图行缓存
     ```
     purge 轮同时跳过启动期校验（`FlowStartupValidationSkipPostProcessor` 的 Tool/Purge 双条件）；patterns 未配置时输出 WARN 直接退出（防误清）；
   - ④ 新构建**正常启动**（无任何工具属性）：`validateAll()` 真正执行，通过即上线；
   - ④ 新构建**正常启动**（无任何工具属性）：`validateAll()` 真正执行，通过即上线；
   - ⑤ 收敛验证：再以 `tool=report` 跑一次，mismatched=0；发布一条新 flow 确认落库 hash 为新算法；
   - ⑥ 运行期观察无 `definitionHashMismatch` 拒绝解析日志。
2. **钉钉社交登录回归（验收 5）**：钉钉（新版 API DINGTALK_V2）登录 → 用户资料提取正常（openId 归一化、unionId 保留、手机号解析）。
3. **SMS 回归（验收 6）**：发送验证码 + 检查记录 `template_param` 落库正常（server 侧 IamObservabilityConfiguration 等写侧已切 JsonUtils/Jackson；AliYunSmsExecutor 属框架层，回退后维持原样）。
4. **管理台回归（验收 7）**：用户/组织/菜单/岗位/角色列表回显（customData 回显字段）正常；数据保护目录加载正常（protected-fields.json 解析）；**缓存管理页（/admin/application-cache，前端 api/cache.ts）分页/删键/模糊清理正常**（后端类已迁 platform 领域、路由未动）。
5. **telemetry/outbox 回归（验收 8）**：审计 outbox 发布与投递正常（含存量行可读——存量 payload 均为标准 JSON，Jackson 反读无障碍）。

### 11.4 生产发版单操作项

- **flow content_hash 重算按 11.3-1 停服维护窗口模式执行**（停旧服 → tool=report → tool=apply 纯重算 → **purge 轮失效全部旧缓存** → 正常启动 → report 收敛验证）——不能「部署后在线调 apply」（鸡生蛋：validator 启动即炸）；**缓存失效由 purge 轮经 Spring 模板集群路由完成，无需运维执行任何 Redis 命令**；
- apollo-iam-server / apollo-platform 消费方无感（Dubbo API 零改动、wire 不变），无需锁步发版；可选重建冒烟；
- JustAuth 传递 fastjson 由 BOM 钉版 1.2.83 兜底，无需动作；
- **框架层无变更无需发布**（11.5 回退后 sparkzxl-framework 与 Nexus 既有版本一致），发布物仅 spark-iam（justauth）、spark-data-protection（SDK）、spark-iam-server。

### 11.5 范围裁决：框架层回退（2026-11-15 用户裁决）

**裁决**：fastjson 的移除仅限 spark-iam、spark-iam-server（及随批的 spark-data-protection 单文件）第一方代码；**sparkzxl-framework 框架层不宜动**——下游引用面太广、引用代码层面太多、且涉及信创改造（mysql2kingbase / middleware-localization 验证期），不宜扩大基座回归面。

**执行**：

- framework：`255a97da` revert 2923efc0（json/impl/fastjson 整包、StrPool 常量、EchoServiceImpl.OBJECT_TYPES、JsonUtils fallback、gateway/log/feign/sms 散点、sparkzxl-core/sms-starter pom 直接声明、BOM 注释全部恢复原样）+ `204ae1ef` 守卫豁免口径由「过渡（待删包）」改「终态保留」，守卫仅防新增回流；M0（da33baa7：守卫 + Excel 两处仓内等价替换 + 测试基础设施）不受影响保留。
- server：守卫主体由 `com.github.sparkzxl..`（会扫入框架 jar）收窄为本仓四个包根 `com.github.sparkzxl.{oauth,security,generator,integration}..`——sparkzxl-framework 与 spark-iam 框架 jar（`iam..`）的 fastjson 存量不参与判定，justauth 豁免随之取消（包根不在主体内）；已实证 spark-iam 框架仓包根全部为 `iam..`、framework 的 `oauth` 包 6 文件不用 fastjson，收窄无遗漏无误报。
- 保留不变：spark-iam-server M1（41+12 文件）、spark-iam M2（justauth）、spark-data-protection M1b（单文件等价替换）、apollo-workflow 迁移（5439a1c——虽不再是编译硬前置，但读侧原本已用 JsonUtils，写侧替换属等价改进，保留以消解对传递依赖的隐性耦合）。

**影响修正**：

- 验收 1 口径改为三仓（spark-iam-server / spark-iam / spark-data-protection）import 清零；framework 仓 fastjson 存量（23 文件）为终态保留，grep 结果不再要求归零；
- 发版窗不再包含 framework 发布（与 Nexus 既有版本一致），apollo-workflow 的分支锁步依赖随之消解；
- work-apollo 全景 fastjson 专项若立项，届时以 phoenix-framework 链为主战场，sparkzxl-framework 侧维持本终态不再列入。**2026-11-15 追加裁决：fastjson 非必要一定废弃，改造仅限 sparkzxl-framework 消费方——work-apollo 全景专项不立项（曾立项 pending 0017 当日取消），work-apollo 链 fastjson 钉 1.2.83 维持现状；本 057 即 fastjson 清理的终点。**

### 11.6 缓存失效入口独立化 + ApplicationCache 家族迁 platform 领域（2026-11-16 用户裁决）

**裁决**：缓存失效是 **0016 包名迁移引发的全局动作**（旧类名 Jackson typing 序列化值遍布 `spark_authorization:*` 全前缀），不属于 flow 重算工具职责——从 FlowContentHashTool 中移除 purge 逻辑（恢复纯重算职责），改为独立的发版窗 purge 启动入口，并复用缓存管理接口能力。

**执行**：

- **ApplicationCache 家族迁移**：`ApplicationCacheController/Service/ServiceImpl/DTO/VO` 从 oauth 领域（`administration/oauth/interfaces|application` + shared 接口）迁至 **platform 领域**（`administration/platform/interfaces|application`），类前缀改为 **`PlatformCache*`**（PlatformCacheController/PlatformCacheService/PlatformCacheServiceImpl/PlatformCacheDTO/PlatformCacheVO，shared 接口定义随之迁出）；**路由保持 `/admin/application-cache` 不变**（spark-user-web `src/api/cache.ts` 在用，前端契约零改动）。
- **StaleCachePurgeRunner**（platform/application/service）：`ApplicationRunner`，`@ConditionalOnProperty spark.iam.cache.purge-all=true` 激活；复用 `PlatformCacheService.clearByKey`（SCAN+UNLINK，集群路由由 Spring 模板处理）失效 `spark_authorization:*` 与 `spark-iam:flow:*` 两族后 `System.exit(0)`——**无需运维在集群节点执行 Redis 命令**。
- **FlowStartupValidationSkipPostProcessor 双条件**：`AnyNestedCondition`（`apollo.flow.content-hash.tool` 存在 **或** `spark.iam.cache.purge-all=true`）——purge 轮启动时旧缓存尚在（flow 旧 hash 不匹配会让 validator 启动失败），purge 属性同样跳过启动期校验。
- **发版流程六步**（§11.3）：停旧服 → tool=report → tool=apply（纯重算）→ **purge 轮** → 正常启动 → report 收敛。
- **API 坑**：`ConfigurationPhase` 是 `ConfigurationCondition` 的嵌套枚举（Spring 5.3.31 实证 jar 内无顶层类）——`AnyNestedCondition` 构造器参数须写 `ConfigurationCondition.ConfigurationPhase.REGISTER_BEAN`。
