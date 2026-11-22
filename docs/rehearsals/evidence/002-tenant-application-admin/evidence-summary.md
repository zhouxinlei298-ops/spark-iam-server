# 002 演练证据摘要（脱敏）

> 本文件只保存非敏感摘要；完整日志/截图/DB 明细留存本机不入库（见报告 §13）。
> 秘密核查：口令、secret 明文、CSRF token、数据库凭据均未出现在本文件。

## 1. 缺陷修复前后对照

### F-4（P1）OSS 绑定精度丢失

- 修复前请求载荷（向导「平台默认」，后端收到的 targetId 已失真）：
  `{"serviceCode":"spark-iam-server","purpose":"BUSINESS_ATTACHMENT","configId":<失真数>,"targetId":<失真数>,"enabled":true}` → `OSS发布目标不存在或已停用`（事务回滚，`tenant_info` 0 行）
- oss-options 原始响应（后端防精度设计，字符串形态）：
  `"configId":"2113151343428960258","targetId":"2115322347233222656"`
- 修复后：创建成功 → `sys_oss_purpose_binding` TENANT 行 `config_id=2113151343428960258`（精度无损，DB 复核）

### F-6（P1）停用模板复活链

- 修复前：停用行（status=0）再保存 → `findActiveByCode` 查无 → INSERT 缺 `template_name` → `DataIntegrityViolationException`
- 修复后：恢复启用保存成功，version 7→8，`tenant_bootstrap_template` 单行 id=1 复活、无重复编码行

### F-3（P2）准入文案

- 修复前 toast：`参数校验失败` + `请检查客户端配置后重试`
- 修复后 toast：`客户端协议配置不符合SparkIAM准入规则: redirect URI must be an absolute URI without a fragment`

### F-5（P2）模板启停保存

- 修复前：仅切「启用」开关 → 保存按钮恒灰
- 修复后：仅切开关即可保存（version 6→7, status 1→0）

## 2. 关键 DB 状态摘要

| 核对点 | 结果 |
| --- | --- |
| 租户删除级联（rehearsalt1） | tenant_info / 分组×3 / sys_users / 模板 / 字段 / 应用 / client / secret / scope / 角色 / 组织 / 岗位 / 菜单 / 用户属性 / 用户角色关系 / OSS 绑定 = **全零** |
| 模板行终态 | id=1, version=8, status=1, content=基线（默认类别），无重复行 |
| R-1 五主体删除语义 | org/role/menu/station：主表软删 + 属性行**物理清零**；user：软删 + 属性行**保留 6 行**（L-3 语义） |
| 清理终态 | rehearsal 租户/应用/字典项/分类/用户组全部软删或物理删，0 活跃残留 |

## 3. 接口探测摘要（curl 直打，未认证）

```text
POST /admin/tenant/page            -> 403
POST /admin/dict/page              -> 403
POST /admin/application/page       -> 403
GET  /admin/tenant/bootstrap-template -> 403（稳定；启动早期窗口曾出现一次 200，登记 L-19）
PUT  /admin/tenant/bootstrap-template -> 403
POST /admin/tenant/page（fake CSRF）   -> 403
```

## 4. 测试汇总

```text
pnpm type-check                                    Pass
ApplicationClientAdmissionValidatorTest            1/1
TenantOssBootstrapProvisionerTest                  8/8（断言随 ArgumentException 契约更新）
TenantInfoControllerTest + Bootstrap 三件套        11/11
Client/Policy/ExtAttr 四套                          26/26
```
