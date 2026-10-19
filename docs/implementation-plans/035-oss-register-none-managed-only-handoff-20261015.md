# OSS 托管零静态配置：方案 A 与当前验收边界

- 状态：**已选定方案 A，框架源码已存在 `RegisterMode.NONE`**；目标环境发布与有效快照需逐环境验收。
- 核对日期：2026-10-19；本次未改 Nacos、重启服务或发布制品。

## 1. 当前有效决策

采用 `oss.register: none`，允许没有 `oss.configs`，运行时只接受宿主发布快照。相邻 Sparkzxl 源码 RegisterMode 已有 NONE；历史验证要点见 [事实摘要](../verification/current-document-baseline-20261019.md)，目标环境状态仍需验收。

旧 A/B 待选型与宿主临时 factory 方案 B 不再是实施选项；不增加第二条运行时装配路径。本页为当前有效版本。

## 2. 当前约束

- 保持 OSS starter 启用、宿主托管快照为唯一入口；`register: none` 不等于 `oss.enabled: false`。
- 不从环境变量、文件或静态 Nacos 条目回退凭证与存储配置；快照不可用按现有策略失败关闭。
- 零静态配置不代表已有生效快照；进程启动与 OSS runtime 健康分开验收。
- 历史框架版本决策和生产发布按实际版本核对，不能仅据 SNAPSHOT 名称推断代码相同。

## 3. 验收顺序

核对框架源码/制品 → 宿主依赖与本地验证 → 指定环境配置备份和最小变更 → 重启与有效配置核对 → 发布/订阅快照版本与有效期 → 上传与失败回归 → 回滚验证。每环境单独记录，见 [环境验收台账](../deploy/current-environment-acceptance-20261019.md)。

已有使用步骤以 [OSS 指南](../guides/oss-register-none.md) 为入口。此文不重新开放外部发布或环境修改授权。
