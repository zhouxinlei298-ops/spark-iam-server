# process · archify 交互式图表（图表权威源）

本目录是 `docs/diagrams/` 的**图表权威源**：每张图为 archify 交互式 HTML，同目录同名 `.svg`（auto 双主题）供 markdown 引用。源 `.drawio` 与顶层 `.png/.svg` 已于 2026-12-13 废弃删除（历史版本见 git）。

- **按功能域归类**：`process/<功能域>/<英文目录名>/<名称>.html|.svg`，一源一目录，目录名英文、不带日期；一源多页共存同一目录（client-secret-rotation、otel-standard-access）。
- 功能域：应用能力管理(`application-management`) · 认证与 MFA(`authn-mfa`) · BFF 与多前端(`bff`) · 数据保护(`data-protection`) · 身份供应商与社交登录(`identity-provider`) · OAuth 协议面(`oauth`) · 对象存储(`oss`) · 架构治理与可观测(`platform`) · 公开注册与重置(`registration`) · 租户认证(`tenant`)
- 状态口径见「状态」列；审计与裁决记录见 [AUDIT-REPORT.md](AUDIT-REPORT.md)。入图事实以代码为准，规划内容以虚线/「规划」标注。

## 应用能力管理（`application-management`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `application-capability-overview` | [图1-应用能力管理整体架构.html](application-management/application-capability-overview/图1-应用能力管理整体架构.html) | [SVG](application-management/application-capability-overview/图1-应用能力管理整体架构.svg) | 已按审计修正 |
| `application-detail-page` | [frontend-application-detail-layout.html](application-management/application-detail-page/frontend-application-detail-layout.html) | [SVG](application-management/application-detail-page/frontend-application-detail-layout.svg) | 按前端现状重画（9 Tab · /app-identity 路由） |
| `application-profile-audience` | [application-profile-resource-audience.html](application-management/application-profile-audience/application-profile-resource-audience.html) | [SVG](application-management/application-profile-audience/application-profile-resource-audience.svg) | 审计一致/新增（未修改） |
| `client-secret-rotation` | [client-secret-rotation-and-authentication.html](application-management/client-secret-rotation/client-secret-rotation-and-authentication.html) | [SVG](application-management/client-secret-rotation/client-secret-rotation-and-authentication.svg) | 已按审计修正 |
| `client-secret-rotation` | [client-secret-state-machine.html](application-management/client-secret-rotation/client-secret-state-machine.html) | [SVG](application-management/client-secret-rotation/client-secret-state-machine.svg) | 已按审计修正 |
| `registered-client-capability` | [registered-client-capability-expansion.html](application-management/registered-client-capability/registered-client-capability-expansion.html) | [SVG](application-management/registered-client-capability/registered-client-capability-expansion.svg) | 已按审计修正 |

## 认证与 MFA（`authn-mfa`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `mfa-scope-acr-model` | [mfa-strategy-and-scope-acr-model.html](authn-mfa/mfa-scope-acr-model/mfa-strategy-and-scope-acr-model.html) | [SVG](authn-mfa/mfa-scope-acr-model/mfa-strategy-and-scope-acr-model.svg) | 已按审计修正 |
| `passkey-mfa-implementation` | [passkey-2fa-mfa-implementation.html](authn-mfa/passkey-mfa-implementation/passkey-2fa-mfa-implementation.html) | [SVG](authn-mfa/passkey-mfa-implementation/passkey-2fa-mfa-implementation.svg) | 已按审计修正 |
| `sensitive-stepup-interaction` | [051-sensitive-operation-stepup-interaction-20261031.html](authn-mfa/sensitive-stepup-interaction/051-sensitive-operation-stepup-interaction-20261031.html) | [SVG](authn-mfa/sensitive-stepup-interaction/051-sensitive-operation-stepup-interaction-20261031.svg) | 已按审计修正 |
| `sensitive-stepup-sequence` | [051-sensitive-operation-stepup-plan-20261031.html](authn-mfa/sensitive-stepup-sequence/051-sensitive-operation-stepup-plan-20261031.html) | [SVG](authn-mfa/sensitive-stepup-sequence/051-sensitive-operation-stepup-plan-20261031.svg) | 已按审计修正 |

## BFF 与多前端（`bff`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `authorization-bff-flow` | [authorization-and-bff-flow.html](bff/authorization-bff-flow/authorization-and-bff-flow.html) | [SVG](bff/authorization-bff-flow/authorization-and-bff-flow.svg) | 已按审计修正 |
| `bff-resource-boundary` | [bff-resource-api-flow.html](bff/bff-resource-boundary/bff-resource-api-flow.html) | [SVG](bff/bff-resource-boundary/bff-resource-api-flow.svg) | 已按审计修正 |
| `multi-frontend-deployment` | [multi-frontend-deployment-20261010.html](bff/multi-frontend-deployment/multi-frontend-deployment-20261010.html) | [SVG](bff/multi-frontend-deployment/multi-frontend-deployment-20261010.svg) | 已按审计修正 |
| `multi-frontend-interaction-routing` | [multi-frontend-interaction-page-routing.html](bff/multi-frontend-interaction-routing/multi-frontend-interaction-page-routing.html) | [SVG](bff/multi-frontend-interaction-routing/multi-frontend-interaction-page-routing.svg) | 已按审计修正 |

## 数据保护（`data-protection`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `data-protection-host` | [data-protection-architecture.html](data-protection/data-protection-host/data-protection-architecture.html) | [SVG](data-protection/data-protection-host/data-protection-architecture.svg) | 已按审计修正 |
| `data-protection-service` | [data-protection-service.html](data-protection/data-protection-service/data-protection-service.html) | [SVG](data-protection/data-protection-service/data-protection-service.svg) | 已按审计修正 |
| `user-plaintext-reveal` | [user-plaintext-reveal-flow-20261027.html](data-protection/user-plaintext-reveal/user-plaintext-reveal-flow-20261027.html) | [SVG](data-protection/user-plaintext-reveal/user-plaintext-reveal-flow-20261027.svg) | 审计一致/新增（未修改） |

## 身份供应商与社交登录（`identity-provider`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `identity-provider-platform` | [身份供应商平台目标架构.html](identity-provider/identity-provider-platform/身份供应商平台目标架构.html) | [SVG](identity-provider/identity-provider-platform/身份供应商平台目标架构.svg) | 规划稿 · 已标注 |
| `provider-config-login-loop` | [供应商配置到登录闭环.html](identity-provider/provider-config-login-loop/供应商配置到登录闭环.html) | [SVG](identity-provider/provider-config-login-loop/供应商配置到登录闭环.svg) | 规划稿 · 已标注 |
| `social-login-data-model` | [social-login-data-model.html](identity-provider/social-login-data-model/social-login-data-model.html) | [SVG](identity-provider/social-login-data-model/social-login-data-model.svg) | 高度一致，补审计表与规划标注 |

## OAuth 协议面（`oauth`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `claim-mapper-spi` | [protocol-claim-mapper-two-layer-spi.html](oauth/claim-mapper-spi/protocol-claim-mapper-two-layer-spi.html) | [SVG](oauth/claim-mapper-spi/protocol-claim-mapper-two-layer-spi.svg) | 已按审计修正 |
| `error-handling-comparison` | [error-handling-current-vs-lightweight-20261026.html](oauth/error-handling-comparison/error-handling-current-vs-lightweight-20261026.html) | [SVG](oauth/error-handling-comparison/error-handling-current-vs-lightweight-20261026.svg) | 已按审计修正 |
| `flow-resolution-lifecycle` | [flow-resolution-and-lifecycle.html](oauth/flow-resolution-lifecycle/flow-resolution-and-lifecycle.html) | [SVG](oauth/flow-resolution-lifecycle/flow-resolution-and-lifecycle.svg) | 已按审计修正 |
| `introspection-scope-registration` | [050-introspection-scope-registration-plan-20261029.html](oauth/introspection-scope-registration/050-introspection-scope-registration-plan-20261029.html) | [SVG](oauth/introspection-scope-registration/050-introspection-scope-registration-plan-20261029.svg) | 已按审计修正 |
| `oauth-context-binding` | [oauth-context-binding-consolidation.html](oauth/oauth-context-binding/oauth-context-binding-consolidation.html) | [SVG](oauth/oauth-context-binding/oauth-context-binding-consolidation.svg) | 已按审计修正 |
| `oauth-host-failure-contract` | [oauth-host-failure-contract-flow-20261022.html](oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.html) | [SVG](oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg) | 已按审计修正 |
| `oauth-scope-three-tier` | [oauth-scope-three-tier-model.html](oauth/oauth-scope-three-tier/oauth-scope-three-tier-model.html) | [SVG](oauth/oauth-scope-three-tier/oauth-scope-three-tier-model.svg) | 已按审计修正 |
| `oidc-rp-initiated-logout` | [oidc-rp-initiated-logout-sequence-20261009.html](oauth/oidc-rp-initiated-logout/oidc-rp-initiated-logout-sequence-20261009.html) | [SVG](oauth/oidc-rp-initiated-logout/oidc-rp-initiated-logout-sequence-20261009.svg) | 审计一致/新增（未修改） |
| `par-request-uri` | [par-request-uri-flow.html](oauth/par-request-uri/par-request-uri-flow.html) | [SVG](oauth/par-request-uri/par-request-uri-flow.svg) | 审计一致/新增（未修改） |
| `password-ca-extension-grant` | [password-ca-extension-grant-flow.html](oauth/password-ca-extension-grant/password-ca-extension-grant-flow.html) | [SVG](oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg) | 已按审计修正 |
| `protocol-plane-configuration` | [protocol-plane-configuration-sources.html](oauth/protocol-plane-configuration/protocol-plane-configuration-sources.html) | [SVG](oauth/protocol-plane-configuration/protocol-plane-configuration-sources.svg) | 审计一致/新增（未修改） |
| `trusted-introspection` | [trusted-introspection-decision.html](oauth/trusted-introspection/trusted-introspection-decision.html) | [SVG](oauth/trusted-introspection/trusted-introspection-decision.svg) | 已按审计修正 |

## 对象存储（`oss`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `oss-register-none-startup` | [oss-register-none-startup-order.html](oss/oss-register-none-startup/oss-register-none-startup-order.html) | [SVG](oss/oss-register-none-startup/oss-register-none-startup-order.svg) | 审计一致/新增（未修改） |
| `oss-storage-audit-archive` | [oss-storage-audit-archive-20261006.html](oss/oss-storage-audit-archive/oss-storage-audit-archive-20261006.html) | [SVG](oss/oss-storage-audit-archive/oss-storage-audit-archive-20261006.svg) | 规划稿 · 已标注 |
| `oss-upload-part-proxy` | [oss-upload-dual-part-proxy-workflow.html](oss/oss-upload-part-proxy/oss-upload-dual-part-proxy-workflow.html) | [SVG](oss/oss-upload-part-proxy/oss-upload-dual-part-proxy-workflow.svg) | 审计一致/新增（未修改） |
| `oss-upload-transfer-sequence` | [oss-upload-transfer-sequence-20261213.html](oss/oss-upload-transfer-sequence/oss-upload-transfer-sequence-20261213.html) | [SVG](oss/oss-upload-transfer-sequence/oss-upload-transfer-sequence-20261213.svg) | 审计一致/新增（未修改） |
| `oss-upload-transfer-strategy` | [oss-upload-transfer-strategy-20261213.html](oss/oss-upload-transfer-strategy/oss-upload-transfer-strategy-20261213.html) | [SVG](oss/oss-upload-transfer-strategy/oss-upload-transfer-strategy-20261213.svg) | 审计一致/新增（未修改） |

## 架构治理与可观测（`platform`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `administration-invocation-context` | [administration-invocation-context-binding.html](platform/administration-invocation-context/administration-invocation-context-binding.html) | [SVG](platform/administration-invocation-context/administration-invocation-context-binding.svg) | 已按审计修正 |
| `ddd-module-boundaries` | [ddd-and-module-boundaries.html](platform/ddd-module-boundaries/ddd-and-module-boundaries.html) | [SVG](platform/ddd-module-boundaries/ddd-and-module-boundaries.svg) | 已按审计修正 |
| `iam-persistence-boundaries` | [iam-persistence-boundaries.html](platform/iam-persistence-boundaries/iam-persistence-boundaries.html) | [SVG](platform/iam-persistence-boundaries/iam-persistence-boundaries.svg) | 已按审计修正 |
| `multi-dialect-comparison` | [multi-dialect-strategy-comparison-20261118.html](platform/multi-dialect-comparison/multi-dialect-strategy-comparison-20261118.html) | [SVG](platform/multi-dialect-comparison/multi-dialect-strategy-comparison-20261118.svg) | 已按审计修正 |
| `otel-standard-access` | [otel-context-propagation-and-boundaries.html](platform/otel-standard-access/otel-context-propagation-and-boundaries.html) | [SVG](platform/otel-standard-access/otel-context-propagation-and-boundaries.svg) | 部分规划 · 已标注 |
| `otel-standard-access` | [otel-standard-access-flow.html](platform/otel-standard-access/otel-standard-access-flow.html) | [SVG](platform/otel-standard-access/otel-standard-access-flow.svg) | 部分规划 · 已标注 |
| `user-security-lifecycle` | [user-security-lifecycle-dimensions-20261111.html](platform/user-security-lifecycle/user-security-lifecycle-dimensions-20261111.html) | [SVG](platform/user-security-lifecycle/user-security-lifecycle-dimensions-20261111.svg) | 规划稿 · 已标注 |

## 公开注册与重置（`registration`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `altcha-challenge` | [altcha-challenge-sequence-20261023.html](registration/altcha-challenge/altcha-challenge-sequence-20261023.html) | [SVG](registration/altcha-challenge/altcha-challenge-sequence-20261023.svg) | 已按审计修正 |
| `registration-01-trust-boundaries` | [public-registration-security-01-trust-boundaries.html](registration/registration-01-trust-boundaries/public-registration-security-01-trust-boundaries.html) | [SVG](registration/registration-01-trust-boundaries/public-registration-security-01-trust-boundaries.svg) | 已按审计修正 |
| `registration-02-registration-flow` | [public-registration-security-02-registration-flow.html](registration/registration-02-registration-flow/public-registration-security-02-registration-flow.html) | [SVG](registration/registration-02-registration-flow/public-registration-security-02-registration-flow.svg) | 已按审计修正 |
| `registration-03-reset-flow` | [public-registration-security-03-reset-flow.html](registration/registration-03-reset-flow/public-registration-security-03-reset-flow.html) | [SVG](registration/registration-03-reset-flow/public-registration-security-03-reset-flow.svg) | 已按审计修正 |
| `registration-04-state-transitions` | [public-registration-security-04-state-transitions.html](registration/registration-04-state-transitions/public-registration-security-04-state-transitions.html) | [SVG](registration/registration-04-state-transitions/public-registration-security-04-state-transitions.svg) | 已按审计修正 |
| `registration-05-defense-recovery` | [public-registration-security-05-defense-recovery.html](registration/registration-05-defense-recovery/public-registration-security-05-defense-recovery.html) | [SVG](registration/registration-05-defense-recovery/public-registration-security-05-defense-recovery.svg) | 已按审计修正 |
| `self-registration-flow` | [self-service-registration-flow.html](registration/self-registration-flow/self-service-registration-flow.html) | [SVG](registration/self-registration-flow/self-service-registration-flow.svg) | 已按审计修正 |

## 租户认证（`tenant`）

| 目录 | 交互式 HTML | SVG | 状态 |
| --- | --- | --- | --- |
| `tenant-auth-boundary` | [tenant-auth-management-boundary-20261007.html](tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.html) | [SVG](tenant/tenant-auth-boundary/tenant-auth-management-boundary-20261007.svg) | 已按审计修正 |
| `tenant-auth-recovery-sequence` | [tenant-auth-interaction-recovery-sequence-20261007.html](tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.html) | [SVG](tenant/tenant-auth-recovery-sequence/tenant-auth-interaction-recovery-sequence-20261007.svg) | 已按审计修正 |

合计 53 个交互式 HTML + 同名 SVG（10 个功能域，53 个图源目录）。
