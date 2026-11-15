# work-apollo fastjson 清零专项（第一方代码清零 + 守卫防回流，复刻 057 终态模式）

- 编号：pending **0017**
- 日期：2026-11-15
- 状态：**立项待启动；2026-11-15 已完成量化盘点（§1），未动代码**
- 上游依据：[057 fastjson → Jackson 迁移方案](../057-fastjson-to-jackson-migration-plan-20261114.md)（已实施）；本专项为其 §8.4「work-apollo 全景独立专项」的立项展开
- 范围：work-apollo 全景业务仓第一方代码（dataflow / report / expert / user-center / purchase / auth / quota / report / api-docking / gateway）；**phoenix-framework 框架层不动**（与 057 §11.5 对 sparkzxl-framework 的裁决同构）

> 核心结论：无安全紧急性（全工作区 fastjson 钉 1.2.83，无旧版本暴露；expert 已部分自迁 fastjson2 2.0.53），属技术债收口，按迭代节奏分批消化。模式完全复用 057 终态：框架层镜像 `impl/fastjson` 包终态保留 + 业务仓第一方清零 + freeze 守卫防回流。

## 1. 背景与量化盘点（2026-11-15）

### 1.1 版本面（无紧急项）

- work-apollo 各仓 fastjson 自声明/BOM 全部为 **1.2.83**（auth-common、dataflow-base、user-center oauth-sdk/user-dubbo-client、api-docking-sdk 等），无 1.2.7x 旧版本暴露；
- **expert 例外**：`apollo_expert_server` / `apollo_expert_base_server` 已自迁 **fastjson2 2.0.53**（jrzcy-* 模块部分仍留 fastjson 1.2.83）——存在 fastjson1 / fastjson2 两代并存，专项时统一到 Jackson 消除双引擎；
- phoenix-core 自声明 fastjson（框架层，本专项不动，同 sparkzxl-framework 终态口径）。

### 1.2 使用面（约 260 文件）

| 仓 | 文件数（057 §8.4 盘点） | parse 反序列化面（处） | 备注 |
| --- | --- | --- | --- |
| apollo-dataflow | 65 | 24 | parse 面最大仓 |
| expert | 42 | 20 | **无 Git**，先补版本控制；fastjson1+fastjson2 并存 |
| apollo-user-center | 39 | 17 | spark 基座仓（框架例外，但 fastjson 属业务代码照常清理） |
| apollo-purchase | 14 | 12 | |
| apollo-auth | 19 | 12 | |
| apollo-quota | 16 | 8 | |
| apollo-report | 65 | 7 | `master-localization-binjiang` 滨江部署线，分批注意分支 |
| apollo-api-docking | — | 1 | |
| apollo-gateway | 8 | — | 冻结仓，随补丁窗顺手（P2，不入本专项批次） |
| apollo-platform / apollo-iam-server | 0 | 0 | **无 fastjson 议题**（第一方零使用） |

全量形态分布：parse 类 **101 处**（反序列化面，优先）、toJSONString 类 **184 处**（序列化/日志，低危批量）。

## 2. 目标与非目标

**目标**

1. work-apollo 业务仓第一方 `com.alibaba.fastjson` import 清零（分仓分批，每仓独立提交）；
2. expert 统一到 Jackson，消除 fastjson1/fastjson2 双引擎；expert 先补 Git；
3. 每仓 freeze 守卫防回流（复用 057 M0 模板）；
4. 替换后各仓全量测试绿。

**非目标**

- **phoenix-framework 不动**：镜像 `json/impl/fastjson` 包、日期 serializer/codec 族、JsonUtils fallback 分支全部终态保留（同 057 §11.5 对 sparkzxl-framework 的裁决：下游引用面 + 信创验证期）；
- 不迁移业务仓依赖的第三方库内部 fastjson；
- apollo-gateway 冻结仓不设守卫（随补丁窗顺手替换，见批次表）；
- apollo-platform 的 sparkzxl 混用摘除（sparkzxl-core 7 import + dubbo-starter）**不在本专项**——属独立架构收敛项，与 fastjson 无关。

## 3. 替换映射（复用 057 §4）

| fastjson | 替代 |
| --- | --- |
| `JSON.toJSONString(x)` | phoenix 链 JsonUtils SPI `toJson` / Jackson `objectMapper.writeValueAsString` |
| `JSON.parseObject(s, T.class)` | `toJavaObject` / `readValue` |
| `JSON.parseObject(s)` 动态导航 | `readTree` → JsonNode（或 Map 强转，视上下文） |
| `JSONObject` 实体/VO 字段 | `Map<String,Object>`（echo 兼容口径见 057 §11.2-④：声明类型必须 `java.util.Map` 精确命中 MAP_TYPE_NAME） |
| `JSONArray.parseArray` / `parseArray(s, T.class)` | `toJavaList` / `readValue` TypeReference |
| fastjson2（expert） | 一并替换为 Jackson（`com.alibaba.fastjson2.*` 同表映射） |

**M0 前置核实项**：phoenix-core 的 JsonUtils SPI 与 sparkzxl-core 是否同名同款（镜像结构推断存在，需实证 `toJson/toJavaObject/toJavaList` 签名与运行时默认引擎探测顺序）；若缺失则以 Jackson 直用（每仓注入或静态 mapper）。

**行为差异逐点核对**：复用 057 §3 五项差异表（null 字段输出、日期格式、循环引用、注解完备性、解析严格性）。重点：fastjson2 与 fastjson1 的差异面（@JSONField 注解、autoType 关闭语义）在 expert 的处理清单中单独过一遍。

## 4. 实施顺序与里程碑（按 parse 面优先）

| 批次 | 仓 | M0 守卫 | 替换 | 特殊事项 |
| --- | --- | --- | --- | --- |
| 1 | apollo-dataflow | freeze | 65 文件 | parse 面 24 处优先过差异表 |
| 2 | expert | 先补 Git → freeze | 42 文件 | fastjson2 统一 Jackson；jrzcy-* 模块 |
| 3 | apollo-user-center | freeze | 39 文件 | spark 基座仓，Dubbo SDK 面核对 |
| 4 | apollo-purchase / apollo-auth | freeze | 14 + 19 文件 | |
| 5 | apollo-quota / apollo-api-docking | freeze | 16 + 少量 | api-docking-sdk 是被依赖的 SDK，替换需消费方编译联动验证 |
| 6 | apollo-report | freeze | 65 文件 | 滨江部署线分支策略先行确认 |
| P2 | apollo-gateway | 无（冻结仓） | 8 文件 | 随补丁窗，不单独立项 |

每仓交付物：M0 守卫提交 → 替换提交 → 全量测试绿 → 本文档 §11 台账回填。

## 5. 守卫设计

- 每仓一个 `NoFastjsonDependencyArchitectureTest`（复用 057 server M0 模板：FreezingArchRule 冻结存量 → 烧减后删 store 转绝对），主体 = 该仓自身包根（参照 057 §11.5 收窄口径，避免扫入 phoenix/jar 依赖）；
- phoenix-framework 不加守卫（框架层不动，不设回流门）；
- 无测试基础设施的仓参照 057 framework M0：junit5 + archunit-junit5 + surefire（均 test scope）。

## 6. 验收标准

| # | 验收项 | 判据 |
| --- | --- | --- |
| 1 | 第一方 import 清零 | 批次内各仓 `grep 'import com.alibaba.fastjson'`（含 fastjson2）= 0 |
| 2 | 各仓全量测试 | `mvn test` 全绿（含新增守卫） |
| 3 | expert 双引擎消除 | fastjson1/fastjson2 依赖与 import 双清零 |
| 4 | wire 兼容 | Dubbo/HTTP 契约不变，消费方无感（可选冒烟） |
| 5 | 存量数据 | DB 存量 fastjson 写入的 JSON 文本反读正常（标准 JSON，Jackson 无障碍） |

## 7. 影响面

- **Dubbo 消费方**：替换前逐仓核对 API 签名零 fastjson 类型（057 §8.1 同款核查）；
- **api-docking-sdk / user-dubbo-client / oauth-sdk**：是被依赖的 SDK 模块，其替换需消费方编译联动验证后同批提交；
- **前端**：HTTP 契约由 Spring MVC Jackson 产生，替换前后 wire 不变，无感。

## 8. 裁决点（默认已定，可翻转）

| # | 裁决点 | 默认 | 备选 |
| --- | --- | --- | --- |
| D1 | expert 引擎 | 统一 Jackson（消除双引擎） | 维持 fastjson2（与 work-apollo 其余仓不一致，否决） |
| D2 | 守卫粒度 | 每仓 freeze 守卫 | 仅 parse 面前 5 仓 + 其余 grep 验收 |
| D3 | apollo-report 分支 | 先确认滨江部署线策略再动该仓 | master 直接改（有部署线漂移风险，否决） |
| D4 | expert 版本控制 | 专项第 2 批开工前补 Git | 维持无版本控制（任何代码变更不可溯，否决） |

## 9. 工作量估计

| 批次 | 估时 |
| --- | --- |
| 批次 1（dataflow） | 1.5~2 人日 |
| 批次 2（expert，含补 Git + 双引擎） | 1~1.5 人日 |
| 批次 3~5（user-center/purchase/auth/quota/api-docking） | 1.5~2 人日 |
| 批次 6（report） | 1~1.5 人日 |
| P2（gateway 随窗） | 0.5 人日 |
| **合计** | **约 5.5~7.5 人日** |

## 10. 实施记录

| 日期 | 批次 | 提交/验证 | 备注 |
| --- | --- | --- | --- |
| — | — | — | — |
