# 图表目录（docs 下唯一图表位置）

本目录承载 spark-iam-server 全部图表。**2026-12-13 改版**：archify 交互式 HTML 为权威源（含同名 SVG 导出），`.drawio` 与顶层 `.png/.svg` 已废弃删除（历史版本见 git）。

- 权威源与全量索引：[process/README.md](process/README.md)（按功能域归类 `process/<功能域>/<英文目录名>/<名称>.html|.svg`，目录名英文、不带日期）
- 逐图与代码实现的出入审计、修正与裁决记录：[process/AUDIT-REPORT.md](process/AUDIT-REPORT.md)；代码层遗留问题登记：[../implementation-plans/pending/0008-diagram-audit-code-findings-20261213.md](../implementation-plans/pending/0008-diagram-audit-code-findings-20261213.md)
- 图表约束（工具链、目录、现状+规划口径）见仓库根与本仓 `AGENTS.md` 的「图表约束」章节。

## 2026-12-13 改版摘要

| 动作 | 明细 |
| --- | --- |
| 审计 | 52 张重绘图逐条对照实现：完全一致 2 · 高度一致 3 · 有出入 33 · 大部分未实现 3 · 部分未实现 2（后随修正更新） |
| 修正 | 43 张按审计修正（现状+规划双色；规划稿副标题打标），9 张审计一致未动 |
| 合并/退役 | identity-provider-platform → 身份供应商平台目标架构；data-protection-extensibility → data-protection-service；oss-upload direct/relay → dual（双泳道）；social-login-direct-flow.svg 退役（直连链路已被统一 interaction 回调取代）；mfa-strategy-preview.png（零引用）删除 |
| 目录 | 删除顶层 118 个 .drawio/.png/.svg 与旧 docs/process/；oss-upload-dual 迁入 process/workflow/ |
| 导出 | 51 张 HTML 全量导出同名 SVG（auto 双主题）；docs 内 92 处引用迁移并断链校验通过 |
