-- MySQL dump 10.13  Distrib 8.4.11, for Linux (aarch64)
--
-- Host: 127.0.0.1    Database: apollo_admin
-- ------------------------------------------------------
-- Server version	8.4.11

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `auto_segment_sequence`
--

DROP TABLE IF EXISTS `auto_segment_sequence`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `auto_segment_sequence` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `type` varchar(255) NOT NULL COMMENT '类型',
  `max_id` bigint NOT NULL COMMENT '当前id值',
  `step` int NOT NULL COMMENT '步长',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='自增序列';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application`
--

DROP TABLE IF EXISTS `sys_application`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `app_id` varchar(100) NOT NULL COMMENT '应用ID',
  `app_secret` varchar(255) DEFAULT NULL COMMENT '应用密钥',
  `app_name` varchar(100) NOT NULL COMMENT '应用名称',
  `app_url` varchar(100) NOT NULL COMMENT '应用认证地址',
  `icon` varchar(255) DEFAULT NULL COMMENT '应用图标地址',
  `app_type` varchar(64) NOT NULL COMMENT '应用类型 SERVER:服务应用;APP:手机应用;PC:PC网页应用;WAP:手机网页应用',
  `describe_` varchar(200) DEFAULT NULL COMMENT '应用简介',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `uk_application_app_id` (`app_id`),
  KEY `idx_app_name` (`app_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_client`
--

DROP TABLE IF EXISTS `sys_application_client`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_client` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `app_id` varchar(100) NOT NULL COMMENT '应用ID',
  `protocol` varchar(255) NOT NULL COMMENT '协议类型：(oidc，oauth，cas，saml)',
  `redirect_uri` varchar(255) NOT NULL COMMENT '登录成功后回调url',
  `logout_redirect_uri` varchar(255) DEFAULT NULL COMMENT '成功注销后回调url',
  `available` tinyint NOT NULL DEFAULT '1' COMMENT '应用程序的状态，当它为false时，不允许登录',
  `description` varchar(255) DEFAULT NULL COMMENT '应用描述',
  `scopes` varchar(255) NOT NULL COMMENT '授予应用程序的权限范围，用空格分隔，例如:openid email phone',
  `grant_types` varchar(255) NOT NULL COMMENT '授予应用程序的授权类型，用空格分隔',
  `response_type_code` varchar(255) DEFAULT NULL COMMENT '应用程序授予的响应类型字典',
  `response_types` varchar(255) DEFAULT NULL COMMENT '应用程序授予的响应类型，用空格分隔',
  `code_expires_in` bigint unsigned DEFAULT NULL COMMENT '授权码有效时间(秒)',
  `id_token_expires_in` bigint unsigned DEFAULT NULL COMMENT 'Id令牌有效时间(秒)',
  `access_token_expires_in` bigint unsigned NOT NULL DEFAULT '7200' COMMENT '访问令牌有效时间(秒)',
  `refresh_token_expires_in` bigint unsigned NOT NULL DEFAULT '1296000' COMMENT '刷新令牌有效时间(秒)',
  `auto_approve` tinyint NOT NULL DEFAULT '0' COMMENT '当autoApprove为true时，将自动批准授权(不显示确认授权的页面)。',
  `enable_pkce` tinyint NOT NULL DEFAULT '0' COMMENT '是否开启PKCE模式（0.不开启，1.开启）',
  `code_challenge_method` varchar(255) DEFAULT NULL COMMENT 'PKCE挑战码的加密方法',
  `is_restrict_login` tinyint NOT NULL DEFAULT '0' COMMENT '是否限制用户登录（0.不开启，1.开启）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用客户端配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_client_flow_binding`
--

DROP TABLE IF EXISTS `sys_application_client_flow_binding`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_client_flow_binding` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `client_id` varchar(64) NOT NULL COMMENT '客户端ID',
  `flow_type` varchar(32) NOT NULL COMMENT 'Flow类型',
  `selection_mode` varchar(32) NOT NULL DEFAULT 'INHERIT_TENANT' COMMENT '选择模式',
  `custom_flow_key` varchar(64) DEFAULT NULL COMMENT '自定义Flow键',
  `lock_version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_flow_type` (`tenant_id`,`client_id`,`flow_type`),
  KEY `idx_client_custom_flow` (`tenant_id`,`custom_flow_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户端Flow绑定';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_client_policy`
--

DROP TABLE IF EXISTS `sys_application_client_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_client_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `id_token_signed_response_alg` varchar(16) DEFAULT NULL COMMENT 'ID Token签名算法',
  `token_endpoint_auth_signing_alg` varchar(16) DEFAULT NULL COMMENT '令牌端点签名算法',
  `token_endpoint_auth_method` varchar(32) DEFAULT NULL COMMENT '令牌端点认证方式',
  `subject_type` varchar(16) DEFAULT NULL COMMENT '主体类型',
  `sector_identifier_uri` varchar(512) DEFAULT NULL COMMENT '受控抓取的sector identifier URI',
  `jwks_uri` varchar(1024) DEFAULT NULL COMMENT '受控抓取的客户端公钥JWKS URI',
  `jwks` text COMMENT '仅客户端公钥JWK集，禁止私钥参数',
  `require_auth_time` tinyint DEFAULT NULL COMMENT '是否要求auth_time',
  `default_max_age_seconds` int DEFAULT NULL COMMENT '默认最大认证时长',
  `default_acr_values` varchar(255) DEFAULT NULL COMMENT '默认ACR值',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  `minimum_acr_value` varchar(128) DEFAULT NULL COMMENT '客户端最低ACR；低于该等级的请求强制升级',
  `acr_loa_map` varchar(2048) DEFAULT NULL COMMENT '客户端自定义 ACR→LoA 秩映射（JSON 对象）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用客户端策略配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_client_scope`
--

DROP TABLE IF EXISTS `sys_application_client_scope`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_client_scope` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `scope_code` varchar(128) NOT NULL COMMENT 'scope编码',
  `auto_approve` tinyint NOT NULL DEFAULT '0' COMMENT '是否自动批准',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_scope` (`app_id`,`scope_code`),
  KEY `idx_tenant_scope` (`tenant_id`,`scope_code`)
) ENGINE=InnoDB AUTO_INCREMENT=264 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='客户端Scope关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_client_secret`
--

DROP TABLE IF EXISTS `sys_application_client_secret`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_client_secret` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `secret_hash` varchar(255) NOT NULL COMMENT '密钥哈希',
  `secret_hint` varchar(16) DEFAULT NULL COMMENT '密钥提示',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态 ACTIVE/RETIRING/REVOKED',
  `expires_at` datetime DEFAULT NULL COMMENT '到期时间',
  `issued_at` datetime NOT NULL COMMENT '签发时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `active_slot` tinyint GENERATED ALWAYS AS ((case when (`status` = _utf8mb4'ACTIVE') then 1 else NULL end)) STORED,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_active_secret` (`app_id`,`active_slot`),
  KEY `idx_app_status_expiry` (`app_id`,`status`,`expires_at`),
  KEY `idx_tenant_app` (`tenant_id`,`app_id`)
) ENGINE=InnoDB AUTO_INCREMENT=32 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用客户端密钥轮换配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_mfa`
--

DROP TABLE IF EXISTS `sys_application_mfa`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_mfa` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `app_id` varchar(100) NOT NULL COMMENT '应用ID',
  `scene` varchar(64) NOT NULL DEFAULT 'login' COMMENT 'MFA场景',
  `trigger_mode` varchar(16) DEFAULT NULL COMMENT '触发模式',
  `trigger_scopes` varchar(512) DEFAULT NULL COMMENT '触发scope',
  `channel_priority` varchar(255) DEFAULT NULL COMMENT '通道优先级',
  `target_acr` varchar(64) DEFAULT NULL COMMENT '目标ACR',
  `remember_device` tinyint DEFAULT NULL COMMENT '是否记住设备',
  `remember_ttl` int DEFAULT NULL COMMENT '记住设备时长(秒)',
  `enabled` tinyint DEFAULT NULL COMMENT '是否启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `uk_sys_application_mfa_app_scene` (`app_id`,`scene`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用多因素认证配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_resource`
--

DROP TABLE IF EXISTS `sys_application_resource`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_resource` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `app_id` varchar(100) NOT NULL COMMENT '应用ID',
  `authority_id` bigint NOT NULL COMMENT '资源id(菜单id)',
  `authority_type` varchar(10) NOT NULL DEFAULT 'MENU' COMMENT '权限类型MENU:菜单;RESOURCE:资源',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用菜单资源';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_scope`
--

DROP TABLE IF EXISTS `sys_application_scope`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_scope` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `app_id` varchar(100) NOT NULL COMMENT '应用ID',
  `scope_name` varchar(100) NOT NULL COMMENT '授权名称',
  `scope_type` varchar(50) NOT NULL COMMENT '授权类型：(all:全部,user:用户,organization:组织,role:角色,menu:菜单,enterprise:企业,station:岗位)',
  `scope_effect` tinyint NOT NULL DEFAULT '1' COMMENT '授权作用：1.允许，2.拒绝',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用访问授权';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_scope_data`
--

DROP TABLE IF EXISTS `sys_application_scope_data`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_scope_data` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(100) DEFAULT NULL COMMENT '租户id',
  `app_scope_id` varchar(100) NOT NULL COMMENT '应用授权ID',
  `data_type` int NOT NULL DEFAULT '1' COMMENT '数据类型：2.用户，3.组织，4.角色',
  `data_data_id` varchar(100) NOT NULL COMMENT '数据id',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用访问授权数据';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_scope_user`
--

DROP TABLE IF EXISTS `sys_application_scope_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_scope_user` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `username` varchar(50) NOT NULL COMMENT '账号',
  `name` varchar(50) NOT NULL COMMENT '用户全名',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `uk_scope_user_tenant_app_user` (`tenant_id`,`app_id`,`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用授权用户';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_security_policy`
--

DROP TABLE IF EXISTS `sys_application_security_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_security_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `client_auth_max_attempts` int NOT NULL DEFAULT '5' COMMENT '客户端认证最大失败次数',
  `credential_auth_max_attempts` int NOT NULL DEFAULT '5' COMMENT '资源拥有者凭据认证最大失败次数',
  `attempt_window_seconds` int NOT NULL DEFAULT '900' COMMENT '认证失败统计窗口(秒)',
  `lock_duration_seconds` int NOT NULL DEFAULT '900' COMMENT '锁定时长(秒)',
  `ip_allowlist` varchar(1024) DEFAULT NULL COMMENT 'IP白名单',
  `ip_blocklist` varchar(1024) DEFAULT NULL COMMENT 'IP黑名单',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_application_security_policy_app` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用安全策略';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_token_policy`
--

DROP TABLE IF EXISTS `sys_application_token_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_token_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `access_token_ttl_override` int DEFAULT NULL COMMENT 'access token TTL覆盖',
  `refresh_token_ttl_override` int DEFAULT NULL COMMENT 'refresh token TTL覆盖',
  `authorization_code_ttl_override` int DEFAULT NULL COMMENT 'authorization code TTL覆盖',
  `id_token_ttl_override` int DEFAULT NULL COMMENT 'ID token TTL覆盖',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app` (`app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用令牌TTL覆盖策略';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_application_verification_policy`
--

DROP TABLE IF EXISTS `sys_application_verification_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_application_verification_policy` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(128) NOT NULL COMMENT '应用ID',
  `enabled` tinyint(1) NOT NULL DEFAULT '0' COMMENT '启用',
  `policy_kind` varchar(32) NOT NULL DEFAULT 'TWO_FACTOR' COMMENT '策略类型',
  `trigger_mode` varchar(32) NOT NULL COMMENT '触发模式：ALWAYS/ON_SENSITIVE/ON_HIGH_ACR',
  `trigger_scopes` text COMMENT '触发Scope',
  `allowed_verification_methods` varchar(255) NOT NULL COMMENT '允许验证方法',
  `default_verification_method` varchar(32) NOT NULL COMMENT '默认验证方法',
  `user_choice_allowed` tinyint(1) NOT NULL DEFAULT '1' COMMENT '用户可选',
  `authentication_method_rules` text COMMENT '认证方法规则',
  `target_acr` varchar(128) DEFAULT NULL COMMENT '目标ACR',
  `remember_device` tinyint(1) NOT NULL DEFAULT '0' COMMENT '记住设备',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime NOT NULL COMMENT '更新时间',
  `enrollment_guidance_message` varchar(512) DEFAULT NULL COMMENT '未绑定附加验证时的引导文案',
  `enrollment_guidance_url` varchar(512) DEFAULT NULL COMMENT '未绑定附加验证时的引导跳转目标',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_application_verification_policy` (`tenant_id`,`app_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1943238738763075586 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用附加验证策略';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_area`
--

DROP TABLE IF EXISTS `sys_area`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_area` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `value` varchar(20) NOT NULL COMMENT '行政区划编码',
  `label` varchar(255) NOT NULL COMMENT '行政区划名称',
  `pid` varchar(20) NOT NULL COMMENT '上级行政区划编码',
  `level_` tinyint NOT NULL COMMENT '行政区域级别 1:省 2:市 3:区/县 4:街道/乡镇 5:村',
  `universal_standard_code` varchar(255) DEFAULT NULL COMMENT '标准行政区划编码(12位)',
  `sort` tinyint NOT NULL COMMENT '排序',
  `is_expire` tinyint NOT NULL DEFAULT '0' COMMENT '是否过期（0：未过期，1：已过期）',
  `is_custom` tinyint NOT NULL DEFAULT '0' COMMENT '是否自定义（0：国标，1：自定义）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=3632 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='行政区域信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_client_auth_attempt`
--

DROP TABLE IF EXISTS `sys_client_auth_attempt`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_client_auth_attempt` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID',
  `identifier` varchar(128) NOT NULL COMMENT '标识值',
  `identifier_type` varchar(16) NOT NULL COMMENT '标识类型 CLIENT_ID/USERNAME_HASH/IP',
  `attempt_type` varchar(64) NOT NULL COMMENT '尝试类型 CLIENT_AUTH/RESOURCE_OWNER_CREDENTIAL',
  `success` tinyint NOT NULL COMMENT '是否成功',
  `occurred_at` datetime NOT NULL COMMENT '发生时间',
  PRIMARY KEY (`id`),
  KEY `idx_lock_window` (`tenant_id`,`app_id`,`attempt_type`,`identifier_type`,`identifier`,`occurred_at`),
  KEY `idx_app_time` (`app_id`,`occurred_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='认证尝试记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_datasource_config`
--

DROP TABLE IF EXISTS `sys_datasource_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_datasource_config` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NOT NULL COMMENT '租户id',
  `code` varchar(255) DEFAULT NULL COMMENT '数据源编码',
  `name` varchar(255) DEFAULT NULL COMMENT '数据源名称',
  `db_type` varchar(32) NOT NULL COMMENT '数据库类型',
  `host` varchar(255) DEFAULT NULL COMMENT '主机',
  `port` int DEFAULT NULL COMMENT '端口',
  `database_name` varchar(128) NOT NULL COMMENT '库名',
  `username` varchar(255) NOT NULL COMMENT '数据源用户名',
  `password` varchar(255) NOT NULL COMMENT '数据源密码',
  `status` tinyint(1) DEFAULT NULL COMMENT '是否启用（1是0否）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='数据源配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_dict`
--

DROP TABLE IF EXISTS `sys_dict`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id` varchar(50) DEFAULT NULL COMMENT '父级id',
  `data_type` varchar(50) NOT NULL COMMENT '数据类别',
  `data_tags` varchar(100) DEFAULT NULL COMMENT '数据标签，多个标签，"|"分割',
  `data_code` varchar(200) NOT NULL COMMENT '数据编码',
  `data_name` varchar(200) NOT NULL COMMENT '数据名称',
  `data_value` varchar(200) NOT NULL COMMENT '数据值',
  `universal_standard_code` varchar(50) DEFAULT NULL COMMENT '通用标准代码',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `sort` int NOT NULL DEFAULT '1' COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：禁用，1：启用）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `UK_SYS_DICT` (`data_type`,`data_code`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=2061006000000000304 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='数据词典';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_dict_category`
--

DROP TABLE IF EXISTS `sys_dict_category`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_dict_category` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `type` varchar(64) NOT NULL COMMENT '类型：(system:系统配置,business:业务配置)',
  `code` varchar(64) NOT NULL COMMENT '编码一颗树仅仅有一个统一的编码',
  `name` varchar(100) NOT NULL COMMENT '名称',
  `describe_` varchar(200) DEFAULT NULL COMMENT '描述',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=2061006000000000301 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='字典类型';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_enterprise`
--

DROP TABLE IF EXISTS `sys_enterprise`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_enterprise` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `social_credit_code` varchar(18) NOT NULL COMMENT '社会信用证代码',
  `enterprise_name` varchar(100) NOT NULL COMMENT '企业名称',
  `enterprise_type` varchar(100) DEFAULT NULL COMMENT '企业类型:(多个竖线分割)',
  `enterprise_tags` varchar(255) DEFAULT NULL COMMENT '企业标签:(多个竖线分割)',
  `main_roles` varchar(255) DEFAULT NULL COMMENT '主体角色',
  `unit_property` varchar(32) DEFAULT NULL COMMENT '单位性质',
  `unit_category` varchar(32) DEFAULT NULL COMMENT '单位类别',
  `office_address` varchar(150) DEFAULT NULL COMMENT '办公地址',
  `province_code` varchar(16) DEFAULT NULL COMMENT '省行政区域码',
  `city_code` varchar(16) DEFAULT NULL COMMENT '市行政区域码',
  `area_code` varchar(16) DEFAULT NULL COMMENT '区行政区域码',
  `register_address` varchar(150) DEFAULT NULL COMMENT '注册地址',
  `legal_person_name` varchar(50) DEFAULT NULL COMMENT '法定代表人',
  `legal_person_id_number` varchar(1024) DEFAULT NULL COMMENT '法定代表人身份证号码密文',
  `legal_person_phone` varchar(1024) DEFAULT NULL COMMENT '法定代表人联系电话密文',
  `contact_name` varchar(32) DEFAULT NULL COMMENT '联系人姓名',
  `contact_phone` varchar(1024) DEFAULT NULL COMMENT '联系人手机号密文',
  `contact_email` varchar(1024) DEFAULT NULL COMMENT '联系人邮箱密文',
  `registered_capital` decimal(16,2) DEFAULT NULL COMMENT '注册资本',
  `establish_date` date DEFAULT NULL COMMENT '成立日期',
  `enterprise_business_scope` varchar(255) DEFAULT NULL COMMENT '企业经营范围',
  `enterprise_introduction` varchar(255) DEFAULT NULL COMMENT '企业简介',
  `industry_type` varchar(255) DEFAULT NULL COMMENT '行业类型',
  `business_license_start_date` date DEFAULT NULL COMMENT '营业执照开始时间',
  `business_license_end_date` date DEFAULT NULL COMMENT '营业执照结束时间',
  `business_license_file` text COMMENT '营业执照文件',
  `agent_authorization_file` text COMMENT '经办人授权书',
  `register_source` tinyint NOT NULL DEFAULT '0' COMMENT '企业注册来源（0.自身注册，1.工保通，2.第三方）',
  `integrity_score` int NOT NULL DEFAULT '100' COMMENT '企业诚信分',
  `total_score` decimal(11,2) NOT NULL DEFAULT '100.00' COMMENT '综合评分',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：禁用，1：启用）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `contact_address` varchar(255) DEFAULT NULL COMMENT '联系地址',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_social_credit_code` (`social_credit_code`,`tenant_id`) USING BTREE,
  KEY `idx_name` (`enterprise_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_enterprise_auth`
--

DROP TABLE IF EXISTS `sys_enterprise_auth`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_enterprise_auth` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `social_credit_code` varchar(18) NOT NULL COMMENT '统一社会信用代码',
  `enterprise_name` varchar(100) NOT NULL COMMENT '企业名称',
  `enterprise_type` varchar(100) DEFAULT NULL COMMENT '企业类型',
  `auth_type` tinyint NOT NULL DEFAULT '0' COMMENT '认证方式：0-人工认证，1-CA认证',
  `province_code` varchar(16) DEFAULT NULL COMMENT '省行政区域码',
  `city_code` varchar(16) DEFAULT NULL COMMENT '市行政区域码',
  `area_code` varchar(16) DEFAULT NULL COMMENT '区行政区域码',
  `register_address` varchar(255) DEFAULT NULL COMMENT '注册地址',
  `legal_person_name` varchar(50) DEFAULT NULL COMMENT '法定代表人',
  `establish_date` date DEFAULT NULL COMMENT '成立日期',
  `business_license_file` text COMMENT '营业执照文件',
  `agent_authorization_file` text COMMENT '经办人授权书',
  `apply_user_name` varchar(50) NOT NULL COMMENT '申请人名称',
  `apply_user_phone` varchar(1024) DEFAULT NULL COMMENT '申请人手机号密文',
  `user_id` bigint NOT NULL COMMENT '账号ID',
  `username` varchar(50) NOT NULL COMMENT '账号',
  `name` varchar(50) NOT NULL COMMENT '账号名称',
  `apply_pass` tinyint DEFAULT NULL COMMENT '认证是否通过',
  `apply_result` tinyint DEFAULT NULL COMMENT '认证结果',
  `apply_fail_reason` varchar(500) DEFAULT NULL COMMENT '认证失败原因',
  `pass_time` datetime DEFAULT NULL COMMENT '认证完成时间',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业认证信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_enterprise_ca`
--

DROP TABLE IF EXISTS `sys_enterprise_ca`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_enterprise_ca` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `social_credit_code` varchar(18) NOT NULL COMMENT '社会信用证代码',
  `enterprise_name` varchar(100) NOT NULL COMMENT '企业名称',
  `ca_supplier` varchar(100) NOT NULL COMMENT 'CA供应商',
  `ca_supplier_name` varchar(255) NOT NULL COMMENT 'CA供应商名称',
  `ca_ukey_sn` varchar(255) NOT NULL COMMENT 'UKey序列号',
  `bind_time` datetime NOT NULL COMMENT '绑定时间',
  `bind_user_id` bigint NOT NULL COMMENT '绑定用户ID',
  `bind_user_account` varchar(255) NOT NULL COMMENT '绑定用户账号',
  `bind_user_name` varchar(255) NOT NULL COMMENT '绑定用户姓名',
  `channel_id` varchar(150) DEFAULT NULL COMMENT '渠道ID',
  `effective_time` datetime NOT NULL COMMENT '生效时间',
  `expiration_time` datetime NOT NULL COMMENT '到期时间',
  `ca_original_data` text NOT NULL COMMENT 'CA原始数据',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（0：禁用，1：启用）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `ca_issuer` varchar(255) NOT NULL COMMENT 'CA颁发者',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_ca_unique_key` (`tenant_id`,`social_credit_code`,`ca_supplier`,`ca_ukey_sn`) USING BTREE COMMENT 'CA唯一索引',
  KEY `idx_enterprise_ca_enterprise_name` (`enterprise_name`) USING BTREE,
  KEY `idx_enterprise_ca_tenant_social_credit_code` (`tenant_id`,`social_credit_code`) COMMENT 'CA租户统一社会信用代码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业CA信息表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_enterprise_qualification`
--

DROP TABLE IF EXISTS `sys_enterprise_qualification`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_enterprise_qualification` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `social_credit_code` varchar(18) NOT NULL COMMENT '统一社会信用代码',
  `enterprise_name` varchar(100) NOT NULL COMMENT '企业名称',
  `qualification_type` varchar(255) NOT NULL COMMENT '资质类别',
  `qualification_name` varchar(255) NOT NULL COMMENT '资质名称',
  `qualification_code` varchar(255) DEFAULT NULL COMMENT '资质证书编号',
  `qualification_end_time` date DEFAULT NULL COMMENT '资质截止日期',
  `qualification_img` text COMMENT '资质证书照片',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_enterprise_qualification_tenant_social_credit_code` (`tenant_id`,`social_credit_code`) COMMENT '企业资质租户统一社会信用代码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业资质';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_enterprise_subject`
--

DROP TABLE IF EXISTS `sys_enterprise_subject`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_enterprise_subject` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `social_credit_code` varchar(18) NOT NULL COMMENT '统一社会信用代码',
  `enterprise_name` varchar(100) NOT NULL COMMENT '企业名称',
  `open_bank_account` varchar(1024) DEFAULT NULL COMMENT '基本户账号密文',
  `open_bank_account_name` varchar(255) NOT NULL COMMENT '基本户户名',
  `open_bank_name` varchar(255) NOT NULL COMMENT '基本户开户行名称',
  `scan_file` text COMMENT '基本户凭证扫描件',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `uk_tenant_id_credit_code` (`tenant_id`,`social_credit_code`) USING BTREE COMMENT '租户和社会企业信用代码唯一性',
  KEY `idx_enterprise_subject_tenant_social_credit_code` (`tenant_id`,`social_credit_code`) COMMENT '企业基本户租户统一社会信用代码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='企业基本户信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_iam_audit_outbox`
--

DROP TABLE IF EXISTS `sys_iam_audit_outbox`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_iam_audit_outbox` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `event_id` varchar(64) NOT NULL COMMENT '事件幂等ID',
  `schema_version` varchar(8) NOT NULL COMMENT '安全审计schema版本',
  `event_type` varchar(64) NOT NULL COMMENT '安全审计事件类型',
  `result` varchar(16) NOT NULL COMMENT '事件结果',
  `payload_json` text NOT NULL COMMENT '已脱敏安全审计载荷',
  `status` varchar(16) NOT NULL COMMENT 'PENDING | PROCESSING | RETRY | SENT | DEAD_LETTER',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '投递失败次数',
  `next_attempt_at` datetime(3) NOT NULL COMMENT '下一次尝试时间',
  `claimed_at` datetime(3) DEFAULT NULL COMMENT '当前认领时间',
  `sent_at` datetime(3) DEFAULT NULL COMMENT '投递完成时间',
  `dead_lettered_at` datetime(3) DEFAULT NULL COMMENT '进入死信时间',
  `last_error_code` varchar(128) DEFAULT NULL COMMENT '最后失败类别',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iam_audit_outbox_event` (`event_id`),
  KEY `idx_iam_audit_outbox_pending` (`status`,`next_attempt_at`,`created_at`),
  KEY `idx_iam_audit_outbox_claim` (`status`,`claimed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='可靠安全审计Outbox';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_iam_audit_record`
--

DROP TABLE IF EXISTS `sys_iam_audit_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_iam_audit_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `event_id` varchar(64) NOT NULL COMMENT '事件幂等ID',
  `schema_version` varchar(8) NOT NULL COMMENT '安全审计schema版本',
  `event_type` varchar(64) NOT NULL COMMENT '安全审计事件类型',
  `result` varchar(16) NOT NULL COMMENT '事件结果',
  `occurred_at` datetime(3) NOT NULL COMMENT '源事件发生时间',
  `recorded_at` datetime(3) NOT NULL COMMENT '审计记录写入时间',
  `tenant_id` varchar(128) DEFAULT NULL COMMENT '租户领域隔离标识',
  `client_id` varchar(128) DEFAULT NULL COMMENT '已验证客户端ID',
  `actor_ref` varchar(128) DEFAULT NULL COMMENT 'opaque操作主体引用',
  `correlation_id` varchar(128) DEFAULT NULL COMMENT '请求关联ID',
  `causation_id` varchar(128) DEFAULT NULL COMMENT '前因事件ID',
  `attributes_json` text COMMENT 'allowlist内的已脱敏扩展字段',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iam_audit_record_event` (`event_id`),
  KEY `idx_iam_audit_record_type_time` (`event_type`,`occurred_at`),
  KEY `idx_iam_audit_record_tenant_time` (`tenant_id`,`occurred_at`),
  KEY `idx_iam_audit_record_correlation` (`correlation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='可靠安全审计记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_iam_event`
--

DROP TABLE IF EXISTS `sys_iam_event`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_iam_event` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `event_id` varchar(64) NOT NULL COMMENT '事件幂等ID',
  `dimension` varchar(32) NOT NULL COMMENT '事件维度：AUTHORIZATION_SERVER | FLOW | IAM_RUNTIME',
  `event_type` varchar(64) NOT NULL COMMENT '维度内稳定事件类型',
  `schema_version` smallint NOT NULL COMMENT '事件信封模式版本',
  `result` varchar(16) NOT NULL COMMENT '事件结果',
  `error_code` varchar(64) DEFAULT NULL COMMENT '脱敏错误码',
  `occurred_at` datetime(3) NOT NULL COMMENT '源事件发生时间',
  `recorded_at` datetime(3) NOT NULL COMMENT '事件入库时间',
  `correlation_id` varchar(64) DEFAULT NULL COMMENT '当前请求关联ID',
  `causation_id` varchar(64) DEFAULT NULL COMMENT '直接前因事件ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) DEFAULT NULL COMMENT '应用ID',
  `grant_type` varchar(32) DEFAULT NULL COMMENT '授权类型',
  `flow_key` varchar(128) DEFAULT NULL COMMENT 'Flow逻辑键',
  `task_id` varchar(128) DEFAULT NULL COMMENT 'Flow任务ID',
  `flow_execution_id` varchar(64) DEFAULT NULL COMMENT '跨请求Flow执行关联ID，不是续办凭据',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '客户端IP',
  `attributes_json` text COMMENT '已脱敏的扩展属性JSON文本',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iam_event_id` (`event_id`),
  KEY `idx_iam_event_tenant_time` (`tenant_id`,`occurred_at`),
  KEY `idx_iam_event_app_time` (`app_id`,`occurred_at`),
  KEY `idx_iam_event_dimension_type_time` (`dimension`,`event_type`,`occurred_at`),
  KEY `idx_iam_event_correlation` (`correlation_id`),
  KEY `idx_iam_event_causation` (`causation_id`),
  KEY `idx_iam_event_retention` (`occurred_at`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='IAM运行时统一事件';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_iam_event_retention_lease`
--

DROP TABLE IF EXISTS `sys_iam_event_retention_lease`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_iam_event_retention_lease` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `lock_name` varchar(64) NOT NULL COMMENT '租约名称',
  `locked_by` varchar(128) DEFAULT NULL COMMENT '持锁实例标识',
  `locked_until` datetime(3) NOT NULL COMMENT '租约到期时间',
  `updated_at` datetime(3) NOT NULL COMMENT '最后更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iam_event_retention_lock` (`lock_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='IAM事件保留任务租约';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_iam_sign_key`
--

DROP TABLE IF EXISTS `sys_iam_sign_key`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_iam_sign_key` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `issuer` varchar(255) NOT NULL COMMENT '稳定的授权服务器发行方',
  `key_id` varchar(128) NOT NULL COMMENT 'JWK kid',
  `key_type` varchar(32) NOT NULL COMMENT 'JWK kty，例如 RSA 或 EC',
  `algorithm` varchar(32) NOT NULL COMMENT 'JWS alg，例如 RS256',
  `state` varchar(16) NOT NULL COMMENT 'PUBLISHED | ACTIVE | RETIRED | REVOKED',
  `active_key_marker` varchar(16) DEFAULT NULL COMMENT '仅 ACTIVE 时为 ACTIVE，用于唯一活动密钥约束',
  `private_key_location` varchar(1024) NOT NULL COMMENT '私钥文件绝对路径，禁止 classpath',
  `content_sha256` char(64) NOT NULL COMMENT '私钥文件内容 SHA-256 摘要',
  `state_version` int NOT NULL DEFAULT '0' COMMENT '状态切换乐观锁版本',
  `published_at` datetime(3) DEFAULT NULL COMMENT '预发布时间',
  `activated_at` datetime(3) DEFAULT NULL COMMENT '激活时间',
  `retired_at` datetime(3) DEFAULT NULL COMMENT '退役时间',
  `revoked_at` datetime(3) DEFAULT NULL COMMENT '撤销时间',
  `created_at` datetime(3) NOT NULL COMMENT '元数据创建时间',
  `updated_at` datetime(3) NOT NULL COMMENT '最后状态变更时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_iam_sign_key_issuer_kid` (`issuer`,`key_id`),
  UNIQUE KEY `uk_iam_sign_key_active` (`issuer`,`algorithm`,`active_key_marker`),
  KEY `idx_iam_sign_key_runtime` (`issuer`,`algorithm`,`state`),
  KEY `idx_iam_sign_key_state_time` (`state`,`updated_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='IAM签名密钥';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_login_log`
--

DROP TABLE IF EXISTS `sys_login_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_login_log` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `request_ip` varchar(50) DEFAULT NULL COMMENT '登录IP',
  `user_id` bigint DEFAULT NULL COMMENT '登录人ID',
  `user_name` varchar(50) DEFAULT NULL COMMENT '登录人姓名',
  `account` varchar(30) DEFAULT NULL COMMENT '登录人账号',
  `description` varchar(255) DEFAULT NULL COMMENT '登录描述',
  `login_date` datetime DEFAULT NULL COMMENT '登录时间',
  `ua` varchar(500) DEFAULT '0' COMMENT '浏览器请求头',
  `browser` varchar(255) DEFAULT NULL COMMENT '浏览器名称',
  `browser_version` varchar(255) DEFAULT NULL COMMENT '浏览器版本',
  `operating_system` varchar(255) DEFAULT NULL COMMENT '操作系统',
  `location` varchar(50) DEFAULT NULL COMMENT '登录地点',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `IDX_ACCOUNT_IP` (`account`,`request_ip`) USING BTREE,
  KEY `IDX_BROWSER` (`browser`) USING BTREE,
  KEY `IDX_LOGIN_DATE` (`login_date`,`account`) USING BTREE,
  KEY `IDX_OPERATING` (`operating_system`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='登录日志';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_menu`
--

DROP TABLE IF EXISTS `sys_menu`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_menu` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(255) NOT NULL COMMENT '菜单编码',
  `label` varchar(100) NOT NULL COMMENT '菜单标题',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父级菜单ID',
  `type` varchar(255) DEFAULT NULL COMMENT '菜单类型（PC,H5）',
  `hidden` tinyint NOT NULL DEFAULT '1' COMMENT '菜单是否可见',
  `icon` varchar(255) DEFAULT NULL COMMENT '菜单图标',
  `path` varchar(255) DEFAULT NULL COMMENT '菜单路径',
  `position` varchar(50) NOT NULL DEFAULT 'left' COMMENT '菜单位置（left:左侧，top:顶部，right:右侧）',
  `action` varchar(255) DEFAULT NULL COMMENT '菜单类型',
  `describe_` varchar(200) DEFAULT NULL COMMENT '描述',
  `sort` tinyint NOT NULL COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `INX_SORT` (`sort`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_menu_attribute`
--

DROP TABLE IF EXISTS `sys_menu_attribute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_menu_attribute` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `menu_id` bigint NOT NULL COMMENT '菜单id',
  `field_type` varchar(255) NOT NULL COMMENT '字段格式类型',
  `field_code` varchar(50) NOT NULL COMMENT '字段code',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `field_value` varchar(1000) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL COMMENT '属性值',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_menu_attr_menu_id` (`menu_id`) USING BTREE COMMENT '产品索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单属性';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_mfa_trusted_device`
--

DROP TABLE IF EXISTS `sys_mfa_trusted_device`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_mfa_trusted_device` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `app_id` varchar(64) NOT NULL COMMENT '应用ID，MFA策略作用域',
  `user_id` bigint NOT NULL COMMENT '用户ID，绑定主体',
  `device_hash` varchar(255) NOT NULL COMMENT '设备凭证哈希，仅存hash永不存明文',
  `acr` varchar(64) DEFAULT NULL COMMENT '建立信任时满足的ACR等级',
  `user_agent` varchar(255) DEFAULT NULL COMMENT '建立时UA快照，便于人工识别',
  `client_ip` varchar(64) DEFAULT NULL COMMENT '建立时IP快照',
  `issued_at` datetime NOT NULL COMMENT '签发时间（完成MFA时）',
  `expires_at` datetime NOT NULL COMMENT '过期时间（issued_at + remember_ttl）',
  `revoked_at` datetime DEFAULT NULL COMMENT '撤销时间，NULL表示有效',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_app_device` (`tenant_id`,`user_id`,`app_id`,`device_hash`),
  KEY `idx_user_app_valid` (`tenant_id`,`user_id`,`app_id`,`expires_at`,`revoked_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='MFA可信设备凭证';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oauth_scope`
--

DROP TABLE IF EXISTS `sys_oauth_scope`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oauth_scope` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `scope_code` varchar(128) NOT NULL COMMENT 'scope编码',
  `scope_name` varchar(128) NOT NULL COMMENT 'scope名称',
  `scope_type` varchar(16) NOT NULL COMMENT '类型 STANDARD/CUSTOM',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `min_acr` varchar(64) DEFAULT NULL COMMENT '最低ACR',
  `is_system_locked` tinyint NOT NULL DEFAULT '0' COMMENT '是否系统锁定',
  `consent_required` tinyint NOT NULL DEFAULT '0' COMMENT '是否需要确认授权',
  `display_on_consent` tinyint NOT NULL DEFAULT '1' COMMENT '是否在同意页显示',
  `discovery_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否发布到 OIDC Discovery',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scope` (`scope_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='全局Scope目录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_operate_log`
--

DROP TABLE IF EXISTS `sys_operate_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_operate_log` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `ip` varchar(64) DEFAULT NULL COMMENT '请求IP',
  `request_url` varchar(255) DEFAULT NULL COMMENT '请求地址',
  `biz_no` varchar(128) DEFAULT NULL COMMENT '业务对象标识',
  `category` varchar(128) NOT NULL COMMENT '操作分类',
  `detail` text COMMENT '已脱敏操作详情',
  `operator_id` varchar(128) DEFAULT NULL COMMENT '操作人ID',
  `operator` varchar(128) DEFAULT NULL COMMENT '操作人',
  `start_time` datetime(3) NOT NULL COMMENT '开始时间',
  `finish_time` datetime(3) NOT NULL COMMENT '完成时间',
  `consume_time` bigint NOT NULL COMMENT '耗时（毫秒）',
  `error_msg` text COMMENT '脱敏异常信息',
  `trace_id` varchar(128) DEFAULT NULL COMMENT '请求追踪ID',
  `created_at` datetime(3) NOT NULL COMMENT '入库时间',
  PRIMARY KEY (`id`),
  KEY `idx_operate_log_tenant_time` (`tenant_id`,`start_time`,`id`),
  KEY `idx_operate_log_tenant_category` (`tenant_id`,`category`,`start_time`),
  KEY `idx_operate_log_tenant_biz` (`tenant_id`,`biz_no`,`start_time`),
  KEY `idx_operate_log_tenant_operator` (`tenant_id`,`operator_id`,`start_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='业务操作审计记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_organization`
--

DROP TABLE IF EXISTS `sys_organization`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_organization` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `label` varchar(255) NOT NULL COMMENT '名称',
  `abbreviation` varchar(255) DEFAULT NULL COMMENT '简称',
  `parent_id` bigint NOT NULL DEFAULT '0' COMMENT '父id',
  `organization_type` varchar(50) DEFAULT NULL COMMENT '组织类型',
  `sort` tinyint NOT NULL COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `describe_` varchar(500) DEFAULT NULL COMMENT '描述',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_organization_type` (`organization_type`) USING BTREE COMMENT '组织类型索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_organization_attribute`
--

DROP TABLE IF EXISTS `sys_organization_attribute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_organization_attribute` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `organization_id` bigint NOT NULL COMMENT '组织id',
  `field_type` varchar(255) NOT NULL COMMENT '字段格式类型',
  `field_code` varchar(50) NOT NULL COMMENT '字段code',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `field_value` varchar(1000) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL COMMENT '属性值',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_product_id` (`organization_id`) USING BTREE COMMENT '产品索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织属性';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_organization_group`
--

DROP TABLE IF EXISTS `sys_organization_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_organization_group` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(100) NOT NULL COMMENT '编码',
  `name` varchar(255) NOT NULL COMMENT '名称',
  `type` varchar(100) NOT NULL COMMENT '结构类型（0:无层级，1:一级结构，2:二级结构，-1:树形结构）',
  `sort` tinyint NOT NULL COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `describe_` varchar(500) DEFAULT NULL COMMENT '描述',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_sys_organization_group_code` (`tenant_id`,`code`,`is_delete`) USING BTREE COMMENT '分组编码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织类别';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_organization_region`
--

DROP TABLE IF EXISTS `sys_organization_region`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_organization_region` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(100) DEFAULT NULL COMMENT '租户id',
  `organization_id` bigint NOT NULL COMMENT '组织id',
  `region_code` varchar(100) NOT NULL COMMENT '行政区划编码',
  `region_name` varchar(255) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci NOT NULL COMMENT '行政区划名称',
  `region_level` int NOT NULL COMMENT '行政区划级别 0:国家 1:省份/直辖市 2:地市 3:区/县 4:街道/乡镇 5:村',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='组织地区关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_config_publication`
--

DROP TABLE IF EXISTS `sys_oss_config_publication`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_config_publication` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `target_id` bigint NOT NULL COMMENT '发布目标ID',
  `request_id` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '幂等请求标识',
  `schema_version` int NOT NULL COMMENT '快照模式版本号',
  `publication_version` bigint NOT NULL COMMENT '发布版本号（目标内递增）',
  `payload_json` text COLLATE utf8mb4_bin NOT NULL COMMENT '发布快照（JSON，不含明文凭据）',
  `payload_sha256` char(64) COLLATE utf8mb4_bin NOT NULL COMMENT '发布快照摘要（SHA-256）',
  `status` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '发布状态（编码见字段说明）',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '失败重试次数',
  `next_retry_at` datetime(3) DEFAULT NULL COMMENT '下次重试时间（UTC，毫秒）',
  `published_at` datetime(3) DEFAULT NULL COMMENT '发布确认时间（UTC，毫秒）',
  `error_code` varchar(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '脱敏错误码',
  `fencing_token` bigint NOT NULL DEFAULT '0' COMMENT '递增防护令牌',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_publication_version` (`target_id`,`publication_version`),
  UNIQUE KEY `uk_oss_publication_request` (`target_id`,`request_id`),
  KEY `ix_oss_publication_retry` (`status`,`next_retry_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS配置发布任务';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_publication_config`
--

DROP TABLE IF EXISTS `sys_oss_publication_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_publication_config` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `target_id` bigint NOT NULL COMMENT '发布目标ID',
  `config_id` bigint NOT NULL COMMENT '挂载存储配置ID',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_publish_config` (`target_id`,`config_id`),
  KEY `ix_oss_publish_config` (`config_id`,`target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS发布目标配置挂载';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_publication_target`
--

DROP TABLE IF EXISTS `sys_oss_publication_target`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_publication_target` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `namespace_id` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT 'Nacos命名空间ID（空串为public）',
  `group_name` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT 'Nacos分组名称',
  `data_id` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '业务侧受控配置DataId',
  `last_allocated_version` bigint NOT NULL DEFAULT '0' COMMENT '最大发布分配版本号',
  `last_verified_version` bigint NOT NULL DEFAULT '0' COMMENT '最大回读确认版本号（0未确认）',
  `last_verified_digest` char(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '回读确认快照摘要（SHA-256）',
  `lock_owner` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '租约持有实例',
  `locked_until` datetime(3) DEFAULT NULL COMMENT '租约到期时间（UTC，毫秒）',
  `fencing_token` bigint NOT NULL DEFAULT '0' COMMENT '递增防护令牌',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  `service_code` varchar(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '固定消费服务编码（旧目标待确认）',
  `name` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '发布目标名称（旧目标待确认）',
  `tenant_scope` varchar(16) COLLATE utf8mb4_bin NOT NULL DEFAULT 'SELECTED' COMMENT '租户范围（ALL全部、SELECTED指定）',
  `enabled` tinyint NOT NULL DEFAULT '0' COMMENT '目标启用状态（0禁用、1启用）',
  `revision` bigint NOT NULL DEFAULT '1' COMMENT '目标定义版本号（递增）',
  `version` bigint NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_publish_target` (`namespace_id`,`group_name`,`data_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS配置发布目标';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_publication_tenant`
--

DROP TABLE IF EXISTS `sys_oss_publication_tenant`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_publication_tenant` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `target_id` bigint NOT NULL COMMENT '发布目标ID',
  `tenant_id` varchar(100) COLLATE utf8mb4_bin NOT NULL COMMENT '允许消费的租户标识',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_publish_tenant` (`target_id`,`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS发布目标租户范围';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_purpose_binding`
--

DROP TABLE IF EXISTS `sys_oss_purpose_binding`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_purpose_binding` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `service_code` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '授权消费服务编码',
  `scope_type` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '作用域类型（PLATFORM平台、TENANT租户）',
  `scope_id` varchar(100) COLLATE utf8mb4_bin NOT NULL COMMENT '作用域标识（平台为PLATFORM，租户为tenant_id）',
  `purpose` varchar(32) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  `config_id` bigint NOT NULL COMMENT '存储配置ID',
  `enabled` tinyint NOT NULL DEFAULT '0' COMMENT '绑定启用状态（0禁用、1启用）',
  `revision` bigint NOT NULL COMMENT '绑定版本号（递增）',
  `version` bigint NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_binding` (`service_code`,`scope_type`,`scope_id`,`purpose`),
  KEY `ix_oss_binding_config` (`config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS用途绑定';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_sealed_credential`
--

DROP TABLE IF EXISTS `sys_oss_sealed_credential`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_sealed_credential` (
  `secret_ref` varchar(39) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS密封凭据引用',
  `envelope` text COLLATE utf8mb4_bin NOT NULL COMMENT '密钥环加密凭据',
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC，毫秒）',
  PRIMARY KEY (`secret_ref`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS服务账号密文';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_storage_check_task`
--

DROP TABLE IF EXISTS `sys_oss_storage_check_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_storage_check_task` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `operation_id` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '幂等操作标识',
  `config_id` bigint NOT NULL COMMENT '存储配置ID',
  `config_revision` bigint NOT NULL COMMENT '检查配置版本号',
  `operation_type` varchar(32) COLLATE utf8mb4_bin NOT NULL COMMENT '检查操作类型（编码见字段说明）',
  `status` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '任务状态（编码见字段说明）',
  `capability` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）',
  `result_json` text COLLATE utf8mb4_bin COMMENT '脱敏检查结果（JSON）',
  `cleanup_object_key` varchar(1024) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '待清理测试对象键',
  `error_code` varchar(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '脱敏错误码',
  `started_at` datetime(3) DEFAULT NULL COMMENT '开始时间（UTC，毫秒）',
  `finished_at` datetime(3) DEFAULT NULL COMMENT '完成时间（UTC，毫秒）',
  `lock_owner` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '租约持有实例',
  `locked_until` datetime(3) DEFAULT NULL COMMENT '租约到期时间（UTC，毫秒）',
  `fencing_token` bigint NOT NULL DEFAULT '0' COMMENT '递增防护令牌',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_check_operation` (`operation_id`),
  KEY `ix_oss_check_config` (`config_id`,`config_revision`),
  KEY `ix_oss_check_pending` (`status`,`locked_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS存储检查任务';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_storage_config`
--

DROP TABLE IF EXISTS `sys_oss_storage_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_storage_config` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `client_id` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS客户端标识（全局唯一、不可变）',
  `name` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '配置名称',
  `purpose` varchar(32) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  `client_type` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '存储类型（minio/aliyun/rustfs）',
  `endpoint` varchar(512) COLLATE utf8mb4_bin NOT NULL COMMENT '存储服务地址',
  `region` varchar(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '存储区域',
  `domain` varchar(512) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '访问域名',
  `bucket_name` varchar(63) COLLATE utf8mb4_bin NOT NULL COMMENT '存储桶名称',
  `object_prefix` varchar(512) COLLATE utf8mb4_bin NOT NULL DEFAULT '' COMMENT '对象键前缀（空串为桶根）',
  `secret_ref` varchar(512) COLLATE utf8mb4_bin NOT NULL COMMENT '数据平面凭据引用（不存明文密钥）',
  `revision` bigint NOT NULL COMMENT '配置版本号（递增）',
  `location_revision` bigint NOT NULL COMMENT '存储位置版本号',
  `write_enabled` tinyint NOT NULL DEFAULT '0' COMMENT '允许新写入（0否、1是）',
  `read_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '允许历史读取（0否、1是）',
  `retired` tinyint NOT NULL DEFAULT '0' COMMENT '退役标记（0正常、1退役）',
  `version` bigint NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  `file_format` text COLLATE utf8mb4_bin COMMENT '允许附件格式（规范化JSON数组）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_oss_client` (`client_id`),
  KEY `ix_oss_purpose` (`purpose`,`write_enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS存储配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_upload_record`
--

DROP TABLE IF EXISTS `sys_oss_upload_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_upload_record` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `md5` varchar(255) DEFAULT NULL COMMENT '文件MD5',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '文件名称',
  `original_file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '原始文件名',
  `object_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '文件路径',
  `digest` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL COMMENT '文件摘要',
  `file_type` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin DEFAULT NULL COMMENT '文件类型',
  `file_bucket` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '数据存储桶',
  `suffix` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '文件后缀名',
  `full_path` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL COMMENT '文件全路径',
  `size` bigint NOT NULL COMMENT '文件大小',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `oss_config_id` bigint DEFAULT NULL COMMENT '原存储配置ID（NULL待确认）',
  `oss_client_id` varchar(128) DEFAULT NULL COMMENT '原OSS客户端标识（NULL待确认）',
  `oss_purpose` varchar(32) DEFAULT NULL COMMENT '原OSS用途编码（oss_purpose）',
  `oss_location_revision` bigint DEFAULT NULL COMMENT '原存储位置版本号',
  `oss_object_version_id` varchar(1024) DEFAULT NULL COMMENT '原供应商对象版本标识',
  `owner_subject_id` varchar(128) DEFAULT NULL COMMENT '所属主体标识',
  `verified_sha256` char(64) DEFAULT NULL COMMENT '已验证文件摘要（SHA-256）',
  `oss_location_status` varchar(16) NOT NULL DEFAULT 'UNRESOLVED' COMMENT '定位状态（UNRESOLVED待确认、CONFIRMED已确认）',
  `upload_policy_revision` bigint DEFAULT NULL COMMENT '校验上传规则版本（旧记录未记录）',
  `detected_media_type` varchar(128) DEFAULT NULL COMMENT '实际检测媒体类型（空为未验证）',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `ix_attachment_oss_config` (`oss_config_id`),
  KEY `ix_attachment_owner` (`tenant_id`,`owner_subject_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='文件上传记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_oss_upload_session`
--

DROP TABLE IF EXISTS `sys_oss_upload_session`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_oss_upload_session` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `session_id` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '服务端上传会话标识',
  `tenant_id` varchar(100) COLLATE utf8mb4_bin NOT NULL COMMENT '所属租户标识',
  `owner_subject_id` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '所属主体标识',
  `purpose` varchar(32) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  `config_id` bigint NOT NULL COMMENT '存储配置ID',
  `client_id` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT 'OSS客户端标识（全局唯一、不可变）',
  `location_revision` bigint NOT NULL COMMENT '存储位置版本号',
  `bucket_name` varchar(63) COLLATE utf8mb4_bin NOT NULL COMMENT '存储桶名称',
  `object_name` varchar(1024) COLLATE utf8mb4_bin NOT NULL COMMENT '服务端对象键',
  `provider_upload_id` varchar(1024) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '供应商上传ID（内部使用）',
  `upload_mode` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '上传模式（SINGLE单PUT、MULTIPART分片）',
  `original_file_name` varchar(255) COLLATE utf8mb4_bin NOT NULL COMMENT '原始文件名',
  `media_type` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '文件媒体类型',
  `md5_hint` char(32) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '客户端MD5提示（非验证摘要）',
  `expected_size_bytes` bigint NOT NULL COMMENT '预期文件大小（字节）',
  `part_size_bytes` bigint NOT NULL COMMENT '分片大小（字节）',
  `expected_part_count` int NOT NULL COMMENT '预期分片数量',
  `parts_json` text COLLATE utf8mb4_bin COMMENT '已验证分片信息（JSON）',
  `verified_size_bytes` bigint DEFAULT NULL COMMENT '已验证文件大小（字节）',
  `verified_sha256` char(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '已验证文件摘要（SHA-256）',
  `etag` varchar(256) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '供应商ETag（非MD5摘要）',
  `object_version_id` varchar(1024) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '供应商对象版本标识',
  `status` varchar(16) COLLATE utf8mb4_bin NOT NULL COMMENT '上传状态（编码见字段说明）',
  `version` bigint NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `expires_at` datetime(3) NOT NULL COMMENT '会话到期时间（UTC，毫秒）',
  `attachment_id` bigint DEFAULT NULL COMMENT '最终附件ID（租户内）',
  `completed_at` datetime(3) DEFAULT NULL COMMENT '登记完成时间（UTC，毫秒）',
  `cleanup_status` varchar(16) COLLATE utf8mb4_bin NOT NULL DEFAULT 'NONE' COMMENT '清理状态（编码见字段说明）',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '失败重试次数',
  `next_retry_at` datetime(3) DEFAULT NULL COMMENT '下次重试时间（UTC，毫秒）',
  `error_code` varchar(64) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '脱敏错误码',
  `lock_owner` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '租约持有实例',
  `locked_until` datetime(3) DEFAULT NULL COMMENT '租约到期时间（UTC，毫秒）',
  `fencing_token` bigint NOT NULL DEFAULT '0' COMMENT '递增防护令牌',
  `created_at` datetime(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  `created_by` varchar(128) COLLATE utf8mb4_bin NOT NULL COMMENT '创建主体标识',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间（UTC，毫秒）',
  `updated_by` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '更新主体标识',
  `upload_policy_revision` bigint DEFAULT NULL COMMENT '初始化上传规则版本（旧会话未记录）',
  `upload_policy_json` text COLLATE utf8mb4_bin COMMENT '初始化上传规则快照（JSON）',
  `detected_media_type` varchar(128) COLLATE utf8mb4_bin DEFAULT NULL COMMENT '实际检测媒体类型（空为未验证）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_file_upload_session` (`session_id`),
  UNIQUE KEY `uk_file_session_attachment` (`tenant_id`,`attachment_id`),
  KEY `ix_file_upload_owner` (`tenant_id`,`owner_subject_id`,`status`),
  KEY `ix_file_upload_expiry` (`status`,`expires_at`),
  KEY `ix_file_upload_cleanup` (`cleanup_status`,`next_retry_at`),
  KEY `ix_file_upload_config` (`config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='文件分片上传会话';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_parameter`
--

DROP TABLE IF EXISTS `sys_parameter`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_parameter` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(255) NOT NULL COMMENT '参数code',
  `name` varchar(255) NOT NULL COMMENT '参数名称',
  `value` varchar(255) NOT NULL COMMENT '参数值',
  `describe_` varchar(255) DEFAULT NULL COMMENT '描述',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `readonly` tinyint NOT NULL DEFAULT '0' COMMENT '只读',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_param_key` (`code`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统参数';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_passkey_credential`
--

DROP TABLE IF EXISTS `sys_passkey_credential`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_passkey_credential` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `user_handle` varchar(128) NOT NULL COMMENT 'WebAuthn用户句柄',
  `credential_id` varchar(2048) CHARACTER SET ascii COLLATE ascii_general_ci NOT NULL COMMENT 'WebAuthn凭据ID',
  `public_key` varbinary(2048) NOT NULL COMMENT 'COSE公钥',
  `alg` int DEFAULT NULL COMMENT '签名算法',
  `rp_id` varchar(255) NOT NULL COMMENT 'RP ID',
  `sign_count` bigint NOT NULL DEFAULT '0' COMMENT '签名计数',
  `backup_eligible` tinyint(1) NOT NULL DEFAULT '0' COMMENT '允许云备份',
  `backup_state` tinyint(1) NOT NULL DEFAULT '0' COMMENT '云备份状态',
  `uv_initialized` tinyint(1) NOT NULL DEFAULT '0' COMMENT '用户验证完成',
  `device_name` varchar(128) DEFAULT NULL COMMENT '设备名称',
  `clone_warning` tinyint(1) NOT NULL DEFAULT '0' COMMENT '克隆标记',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED/REVOKED',
  `last_used_at` datetime DEFAULT NULL COMMENT '最近使用时间',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime NOT NULL COMMENT '更新时间',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `aaguid` char(36) DEFAULT NULL COMMENT '认证器AAGUID；历史行为NULL',
  `attestation_type` varchar(32) DEFAULT NULL COMMENT 'Yubico attestation类型；历史行为NULL',
  `attestation_format` varchar(64) DEFAULT NULL COMMENT 'attestation statement fmt；历史行为NULL',
  `transports` varchar(255) NOT NULL DEFAULT '' COMMENT '注册时上报transport；历史行为空串',
  `clone_warning_at` datetime(3) DEFAULT NULL COMMENT '首次克隆风险时间；历史或无风险行为NULL',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_passkey_credential_id` (`credential_id`),
  KEY `idx_passkey_tenant_user_status` (`tenant_id`,`user_id`,`status`),
  KEY `idx_passkey_tenant_rp_handle` (`tenant_id`,`rp_id`,`user_handle`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Passkey凭据';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_password_block`
--

DROP TABLE IF EXISTS `sys_password_block`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_password_block` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `block_list` varchar(50) NOT NULL COMMENT '拦截名单',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='密码拦截';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_password_security`
--

DROP TABLE IF EXISTS `sys_password_security`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_password_security` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(50) NOT NULL COMMENT '密码安全策略编码',
  `name` varchar(50) NOT NULL COMMENT '密码安全策略名称',
  `subject_type` int NOT NULL DEFAULT '1' COMMENT '主体类型：1.全部，2.用户，3.组织，4.角色',
  `strength_check` tinyint NOT NULL DEFAULT '1' COMMENT '密码强度检测：0.不检测，1.检测',
  `strength_pattern_regexp` varchar(255) DEFAULT NULL COMMENT '密码强度表达式',
  `expire_days` int NOT NULL DEFAULT '-1' COMMENT '密码有效天数：-1.永不过期',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='密码安全配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_definition`
--

DROP TABLE IF EXISTS `sys_platform_flow_definition`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_definition` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_key` varchar(64) NOT NULL COMMENT 'Flow唯一键',
  `flow_type` varchar(32) NOT NULL COMMENT 'Flow类型',
  `version` int NOT NULL DEFAULT '1' COMMENT '定义版本号',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '版本发布状态',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：0否、1是',
  `current_published` tinyint DEFAULT NULL COMMENT '当前生效版本标记：发布为1，其余为NULL',
  `display_name` varchar(128) DEFAULT NULL COMMENT '展示名称',
  `description` varchar(256) DEFAULT NULL COMMENT '定义描述',
  `content_hash` varchar(64) DEFAULT NULL COMMENT '定义内容哈希',
  `lock_version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `created_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `published_by` bigint DEFAULT NULL COMMENT '发布人ID',
  `published_at` datetime DEFAULT NULL COMMENT '发布时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_flow_ver` (`flow_key`,`version`),
  UNIQUE KEY `uk_platform_flow_current` (`flow_type`,`current_published`),
  KEY `idx_platform_flow_type_status` (`flow_type`,`status`),
  KEY `idx_platform_flow_key_status` (`flow_key`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台Flow定义';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_edge`
--

DROP TABLE IF EXISTS `sys_platform_flow_edge`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_edge` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `source_flow_node_key` varchar(128) NOT NULL COMMENT '来源Flow节点键',
  `target_flow_node_key` varchar(128) DEFAULT NULL COMMENT '目标Flow节点键',
  `route_directive` varchar(32) DEFAULT NULL COMMENT '路由指令',
  `system_managed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否系统管理：0否、1是',
  `outcome` varchar(64) NOT NULL COMMENT '来源节点执行结果',
  `label` varchar(128) DEFAULT NULL COMMENT '边展示名称',
  `sort_no` int NOT NULL DEFAULT '10' COMMENT '排序号',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_edge_route` (`flow_definition_id`,`source_flow_node_key`,`outcome`),
  KEY `idx_platform_edge_def` (`flow_definition_id`),
  KEY `idx_platform_edge_source` (`flow_definition_id`,`source_flow_node_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台Flow系统管理结果边';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_event_outbox`
--

DROP TABLE IF EXISTS `sys_platform_flow_event_outbox`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_event_outbox` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `event_type` varchar(64) NOT NULL COMMENT 'Flow领域事件类型',
  `aggregate_id` varchar(128) NOT NULL COMMENT '聚合根ID',
  `tenant_id` varchar(64) DEFAULT NULL COMMENT '租户ID；平台事件为空',
  `payload` text COMMENT '事件载荷JSON',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT '投递状态：PENDING、PROCESSING、SENT、FAILED',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '重试次数',
  `claimed_at` datetime DEFAULT NULL COMMENT '当前处理实例认领时间',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `sent_at` datetime DEFAULT NULL COMMENT '投递时间',
  PRIMARY KEY (`id`),
  KEY `idx_platform_flow_event_status` (`status`,`created_at`),
  KEY `idx_platform_flow_event_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Flow事件outbox';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_execution`
--

DROP TABLE IF EXISTS `sys_platform_flow_execution`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_execution` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `task_id` varchar(64) NOT NULL COMMENT '任务组件ID',
  `flow_node_key` varchar(64) NOT NULL COMMENT 'Flow节点键',
  `requirement` varchar(16) NOT NULL DEFAULT 'REQUIRED' COMMENT '执行要求',
  `condition_evaluator_id` varchar(128) DEFAULT NULL COMMENT '条件求值器ID',
  `config` text COMMENT '节点配置JSON',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_exec_key` (`flow_definition_id`,`flow_node_key`),
  KEY `idx_platform_exec_def` (`flow_definition_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台 Flow 执行节点';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_group`
--

DROP TABLE IF EXISTS `sys_platform_flow_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_group` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `group_key` varchar(64) NOT NULL COMMENT '组稳定键',
  `group_type` varchar(16) NOT NULL DEFAULT 'SUBFLOW' COMMENT '组类型：GROUP/SUBFLOW',
  `requirement` varchar(16) NOT NULL COMMENT '组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL',
  `condition_evaluator_id` varchar(128) DEFAULT NULL COMMENT '组级条件评估器ID',
  `parent_group_key` varchar(64) DEFAULT NULL COMMENT '父组键（第一期为空）',
  `member_flow_node_keys` varchar(2048) NOT NULL COMMENT '有序成员执行键，逗号分隔',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '组展示顺序',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_flow_group` (`flow_definition_id`,`group_key`),
  KEY `idx_platform_flow_group_def` (`flow_definition_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台 Flow 组定义';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_platform_flow_resolution_audit`
--

DROP TABLE IF EXISTS `sys_platform_flow_resolution_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_platform_flow_resolution_audit` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) DEFAULT NULL COMMENT '租户ID',
  `client_id` varchar(64) DEFAULT NULL COMMENT '客户端ID',
  `flow_type` varchar(32) NOT NULL COMMENT 'Flow类型',
  `source` varchar(32) NOT NULL COMMENT 'Flow来源',
  `flow_key` varchar(64) DEFAULT NULL COMMENT '解析到的Flow键',
  `version` int DEFAULT NULL COMMENT '解析到的Flow版本',
  `result` varchar(32) NOT NULL COMMENT '解析结果',
  `reason` varchar(512) DEFAULT NULL COMMENT '降级原因或错误描述',
  `request_id` varchar(64) DEFAULT NULL COMMENT '请求追踪ID',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_platform_flow_resolution_tenant_type` (`tenant_id`,`flow_type`,`created_at`),
  KEY `idx_platform_flow_resolution_result` (`result`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Flow解析审计';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_position`
--

DROP TABLE IF EXISTS `sys_position`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_position` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `type` varchar(50) DEFAULT NULL COMMENT '类型',
  `code` varchar(50) DEFAULT NULL COMMENT '编码',
  `name` varchar(100) NOT NULL COMMENT '名称',
  `organization_id` bigint DEFAULT NULL COMMENT '组织ID',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `describe_` varchar(255) DEFAULT NULL COMMENT '描述',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='职位信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_protected_field_bulk_task`
--

DROP TABLE IF EXISTS `sys_protected_field_bulk_task`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_protected_field_bulk_task` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `task_id` varchar(64) NOT NULL COMMENT '任务ID',
  `operation_type` varchar(16) NOT NULL COMMENT '操作类型：ENCRYPT、DECRYPT',
  `scope_type` varchar(16) NOT NULL DEFAULT 'TENANT' COMMENT '治理范围类型',
  `scope_id` varchar(64) NOT NULL COMMENT '治理范围标识',
  `active_scope_key` varchar(128) DEFAULT NULL COMMENT '活动任务互斥键，终态为NULL',
  `status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态',
  `owner_instance` varchar(128) DEFAULT NULL COMMENT '执行实例',
  `lock_token` varchar(64) DEFAULT NULL COMMENT '租约令牌',
  `lease_until` datetime DEFAULT NULL COMMENT '租约到期时间',
  `operator_id` varchar(64) DEFAULT NULL COMMENT '操作者标识',
  `reason_code` varchar(64) DEFAULT NULL COMMENT '操作原因码',
  `total_count` bigint NOT NULL DEFAULT '0' COMMENT '总数',
  `success_count` bigint NOT NULL DEFAULT '0' COMMENT '成功数',
  `failure_count` bigint NOT NULL DEFAULT '0' COMMENT '失败数',
  `isolation_count` bigint NOT NULL DEFAULT '0' COMMENT '隔离数',
  `started_at` datetime DEFAULT NULL COMMENT '开始时间',
  `finished_at` datetime DEFAULT NULL COMMENT '结束时间',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_protected_bulk_task_id` (`task_id`),
  UNIQUE KEY `uk_protected_bulk_active_scope` (`active_scope_key`),
  KEY `idx_protected_bulk_task_status` (`status`,`lease_until`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='受保护字段批量治理任务';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_protected_field_bulk_task_field`
--

DROP TABLE IF EXISTS `sys_protected_field_bulk_task_field`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_protected_field_bulk_task_field` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `task_id` varchar(64) NOT NULL COMMENT '任务ID',
  `owner_type` varchar(32) NOT NULL COMMENT '主体类型',
  `field_code` varchar(64) NOT NULL COMMENT '受保护字段编码',
  `data_state` varchar(16) NOT NULL DEFAULT 'PLAIN' COMMENT '数据状态',
  `total_count` bigint NOT NULL DEFAULT '0' COMMENT '总数',
  `processed_count` bigint NOT NULL DEFAULT '0' COMMENT '已处理数',
  `success_count` bigint NOT NULL DEFAULT '0' COMMENT '成功数',
  `failure_count` bigint NOT NULL DEFAULT '0' COMMENT '失败数',
  `isolation_count` bigint NOT NULL DEFAULT '0' COMMENT '隔离数',
  `cursor_record_id` bigint NOT NULL DEFAULT '0' COMMENT '批次游标记录ID',
  `batch_token` varchar(128) DEFAULT NULL COMMENT '当前批次令牌',
  `completed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '字段是否完成',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_protected_bulk_task_field` (`task_id`,`owner_type`,`field_code`),
  KEY `idx_protected_bulk_task_field_done` (`task_id`,`completed`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='受保护字段批量任务字段进度';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_protected_field_mode_state`
--

DROP TABLE IF EXISTS `sys_protected_field_mode_state`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_protected_field_mode_state` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `scope_type` varchar(16) NOT NULL DEFAULT 'GLOBAL' COMMENT '治理范围类型，阶段1固定GLOBAL',
  `scope_id` varchar(64) NOT NULL DEFAULT 'GLOBAL' COMMENT '治理范围标识，阶段1固定GLOBAL',
  `feature_status` varchar(16) NOT NULL DEFAULT 'DISABLED' COMMENT '能力状态：ENABLED、DISABLED',
  `runtime_mode` varchar(16) NOT NULL DEFAULT 'DIRECT' COMMENT '运行模式：PROTECTED、DIRECT、MIGRATION',
  `data_state` varchar(16) NOT NULL DEFAULT 'PLAIN' COMMENT '切换范围数据状态摘要',
  `mode_version` bigint NOT NULL DEFAULT '0' COMMENT '模式版本，CAS单调递增',
  `previous_mode` varchar(16) DEFAULT NULL COMMENT '上一次运行模式',
  `target_mode` varchar(16) DEFAULT NULL COMMENT '最近目标运行模式',
  `last_operation_type` varchar(32) DEFAULT NULL COMMENT '最近治理操作类型',
  `reason_code` varchar(64) DEFAULT NULL COMMENT '最近切换原因码',
  `operator_id` varchar(64) DEFAULT NULL COMMENT '操作者标识',
  `approved_by` varchar(64) DEFAULT NULL COMMENT '审批人标识',
  `switched_at` datetime DEFAULT NULL COMMENT '最近切换时间',
  `last_result_code` varchar(32) DEFAULT NULL COMMENT '最近治理结果码',
  `last_failure_reason_code` varchar(64) DEFAULT NULL COMMENT '最近失败原因码',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_protected_mode_scope` (`scope_type`,`scope_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='受保护字段运行模式治理状态';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_protected_field_reveal_audit`
--

DROP TABLE IF EXISTS `sys_protected_field_reveal_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_protected_field_reveal_audit` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `gateway_caller` varchar(128) NOT NULL COMMENT '网关调用方标识',
  `requester_caller` varchar(128) NOT NULL COMMENT '请求调用方标识',
  `owner_type` varchar(64) NOT NULL COMMENT '主体类型',
  `owner_count` int NOT NULL COMMENT '主体数量',
  `field_codes` varchar(512) NOT NULL COMMENT '请求字段编码列表',
  `purpose` varchar(64) NOT NULL COMMENT '明文揭示用途',
  `reason_hash` char(64) NOT NULL COMMENT '揭示原因SHA-256摘要',
  `correlation_id` varchar(128) NOT NULL COMMENT '请求关联ID',
  `result_code` varchar(64) NOT NULL COMMENT '审计结果码',
  `stage` varchar(16) NOT NULL COMMENT '审计阶段',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审计创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_protected_reveal_audit_tenant_created` (`tenant_id`,`created_at`),
  KEY `idx_protected_reveal_audit_correlation` (`correlation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='受保护字段明文揭示审计';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_protected_field_value`
--

DROP TABLE IF EXISTS `sys_protected_field_value`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_protected_field_value` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `owner_type` varchar(32) NOT NULL COMMENT '主体类型',
  `owner_id` bigint NOT NULL COMMENT '主体ID',
  `field_code` varchar(64) NOT NULL COMMENT '受保护字段编码',
  `provider_id` varchar(128) NOT NULL COMMENT '数据保护提供方标识',
  `provider_version` varchar(64) NOT NULL COMMENT '数据保护提供方版本',
  `key_version` int NOT NULL COMMENT '密钥版本',
  `profile_version` int NOT NULL COMMENT '保护配置版本',
  `eq_idx` varchar(256) NOT NULL COMMENT '等值查询索引',
  `masked_value` varchar(256) NOT NULL COMMENT '脱敏展示值',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime NOT NULL COMMENT '更新时间',
  `index_key_version` int DEFAULT NULL COMMENT '索引密钥版本；NULL 表示待按 N+1 索引键完成重算',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_protected_field_owner` (`tenant_id`,`owner_type`,`field_code`,`owner_id`),
  KEY `idx_protected_field_exact` (`tenant_id`,`owner_type`,`field_code`,`eq_idx`,`owner_id`),
  KEY `idx_protected_field_rotation` (`tenant_id`,`owner_type`,`field_code`,`key_version`,`profile_version`,`owner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='受保护字段投影';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_recovery_code`
--

DROP TABLE IF EXISTS `sys_recovery_code`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_recovery_code` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `code_hash` char(64) NOT NULL COMMENT '恢复码摘要',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/USED/DISABLED',
  `used_at` datetime DEFAULT NULL COMMENT '消费时间',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_recovery_code_user_status` (`tenant_id`,`user_id`,`status`)
) ENGINE=InnoDB AUTO_INCREMENT=21 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='恢复码';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_resource`
--

DROP TABLE IF EXISTS `sys_resource`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_resource` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(255) NOT NULL COMMENT '编码',
  `name` varchar(255) NOT NULL COMMENT '名称',
  `type` varchar(255) NOT NULL COMMENT '资源类型(button:按钮,api:接口)',
  `menu_id` bigint DEFAULT NULL COMMENT '菜单ID',
  `path` varchar(255) DEFAULT NULL COMMENT '资源路径',
  `describe_` varchar(255) DEFAULT NULL COMMENT '描述',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `UN_RESOURCE_CODE` (`code`,`tenant_id`,`is_delete`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='资源信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role_attribute`
--

DROP TABLE IF EXISTS `sys_role_attribute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_attribute` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `role_id` bigint NOT NULL COMMENT '角色id',
  `field_type` varchar(255) NOT NULL COMMENT '字段格式类型',
  `field_code` varchar(50) NOT NULL COMMENT '字段code',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `field_value` varchar(1000) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL COMMENT '属性值',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_role_attr_role_id` (`role_id`) USING BTREE COMMENT '产品索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色属性';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role_authority`
--

DROP TABLE IF EXISTS `sys_role_authority`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_authority` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `authority_id` bigint NOT NULL COMMENT '资源id(菜单id)',
  `authority_type` varchar(10) NOT NULL DEFAULT 'MENU' COMMENT '权限类型MENU:菜单;RESOURCE:资源',
  `role_id` bigint NOT NULL COMMENT '角色id',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_role_authority_key` (`role_id`,`authority_type`,`authority_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色的资源';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_role_group`
--

DROP TABLE IF EXISTS `sys_role_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_group` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(100) NOT NULL COMMENT '编码',
  `name` varchar(255) NOT NULL COMMENT '名称',
  `sort` tinyint NOT NULL COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `describe_` varchar(500) DEFAULT NULL COMMENT '描述',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_sys_role_group_code` (`tenant_id`,`code`,`is_delete`) USING BTREE COMMENT '分组编码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色组';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_roles`
--

DROP TABLE IF EXISTS `sys_roles`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_roles` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(50) DEFAULT NULL COMMENT '编码',
  `type` varchar(50) DEFAULT NULL COMMENT '类型',
  `name` varchar(100) NOT NULL COMMENT '名称',
  `describe_` varchar(100) DEFAULT NULL COMMENT '描述',
  `edit_status` tinyint NOT NULL DEFAULT '1' COMMENT '编辑状态 0不可编辑,1不可编辑',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `UN_ROLE_CODE` (`code`,`tenant_id`) USING BTREE,
  KEY `idx_role_code_name` (`code`,`name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_scope_claim_mapper`
--

DROP TABLE IF EXISTS `sys_scope_claim_mapper`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_scope_claim_mapper` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `scope_code` varchar(128) NOT NULL COMMENT 'scope编码，引用 sys_oauth_scope.scope_code',
  `claim_name` varchar(128) NOT NULL COMMENT '声明名称，如 mfa_enabled / userType',
  `source_type` varchar(32) NOT NULL COMMENT '来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC',
  `source_expr` varchar(255) DEFAULT NULL COMMENT '来源表达式：属性键/属性名/静态字面值',
  `token_targets` varchar(128) NOT NULL DEFAULT 'USERINFO' COMMENT '目标令牌位置，逗号分隔',
  `consent_required` tinyint NOT NULL DEFAULT '0' COMMENT '是否需要确认授权',
  `is_system_locked` tinyint NOT NULL DEFAULT '0' COMMENT '是否系统锁定（平台内置不可改）',
  `sort_order` int NOT NULL DEFAULT '0' COMMENT '排序号（声明输出顺序）',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用 0禁用/1启用',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scope_claim` (`scope_code`,`claim_name`),
  KEY `idx_scope_enabled` (`scope_code`,`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='Scope扩展声明映射器';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_sms_record`
--

DROP TABLE IF EXISTS `sys_sms_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_sms_record` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `title` varchar(255) DEFAULT NULL COMMENT '消息标题',
  `type` varchar(100) DEFAULT NULL COMMENT '短信模板ID',
  `type_name` varchar(100) DEFAULT NULL COMMENT '短信模板名称',
  `status` tinyint DEFAULT '0' COMMENT '短信发送状态(0：待发送,1:已发送,-1:发送失败)',
  `context` varchar(1000) DEFAULT NULL COMMENT '消息体',
  `template_param` varchar(1000) DEFAULT NULL COMMENT '模板参数',
  `receiver` varchar(255) DEFAULT NULL COMMENT '接收人',
  `sms_result` text COMMENT '短信发送结果',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3 COMMENT='短信消息记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_social_provider`
--

DROP TABLE IF EXISTS `sys_social_provider`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_social_provider` (
  `id` bigint NOT NULL COMMENT '主键 ID',
  `provider_code` varchar(64) NOT NULL COMMENT '供应商目录编码',
  `display_name` varchar(128) NOT NULL COMMENT '默认展示名称',
  `icon` varchar(512) DEFAULT NULL COMMENT '默认图标',
  `adapter_type` varchar(32) NOT NULL COMMENT '适配器类型，例如 JUSTAUTH',
  `adapter_source` varchar(64) NOT NULL COMMENT '适配器内供应商 source',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_social_provider_code` (`provider_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社交供应商';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_social_provider_config`
--

DROP TABLE IF EXISTS `sys_social_provider_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_social_provider_config` (
  `id` bigint NOT NULL COMMENT '主键 ID',
  `public_id` varchar(80) NOT NULL COMMENT '对 IAM 暴露的稳定供应商配置 ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户 ID',
  `provider_id` bigint NOT NULL COMMENT '供应商目录 ID',
  `config_code` varchar(64) NOT NULL COMMENT '租户内供应商配置编码',
  `display_name` varchar(128) DEFAULT NULL COMMENT '供应商配置展示名称覆盖',
  `display_order` int NOT NULL DEFAULT '0' COMMENT '登录入口展示排序',
  `entry_mode` varchar(32) NOT NULL DEFAULT 'SELECT' COMMENT '入口模式：SELECT、DEFAULT、AUTO_REDIRECT；每租户至多一个 AUTO_REDIRECT',
  `binding_policy` varchar(32) NOT NULL DEFAULT 'REQUIRE_EXISTING' COMMENT 'REQUIRE_EXISTING、SELF_SERVICE_BIND、AUTO_REGISTER',
  `client_id` varchar(255) NOT NULL COMMENT '第三方客户端 ID',
  `client_secret_ref` varchar(512) DEFAULT NULL COMMENT 'KMS/Vault/Nacos 加密密钥引用',
  `secret_state` varchar(32) NOT NULL COMMENT 'PENDING_IMPORT、READY、ROTATING',
  `allowed_scopes` varchar(1024) DEFAULT NULL COMMENT '供应商配置允许的 scope，空格分隔',
  `adapter_settings` text COMMENT '受 schema 校验的适配器 JSON 设置',
  `status` tinyint(1) NOT NULL DEFAULT '0' COMMENT '状态：0-禁用，1-启用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_social_provider_config_public` (`public_id`),
  UNIQUE KEY `uk_social_provider_config_code` (`tenant_id`,`provider_id`,`config_code`),
  KEY `idx_social_provider_config_tenant_status` (`tenant_id`,`status`),
  KEY `idx_social_provider_config_provider` (`provider_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社交供应商配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_social_provider_secret_audit`
--

DROP TABLE IF EXISTS `sys_social_provider_secret_audit`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_social_provider_secret_audit` (
  `id` bigint NOT NULL COMMENT '主键 ID',
  `provider_config_id` bigint NOT NULL COMMENT '供应商配置 ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户 ID',
  `operator_user_id` bigint NOT NULL DEFAULT '0' COMMENT '密钥写入操作者',
  `operator_user_name` varchar(255) NOT NULL COMMENT '密钥写入操作者姓名',
  `operation` varchar(32) NOT NULL COMMENT 'WRITE 或 ROTATE',
  `reference_digest` char(64) NOT NULL COMMENT '密钥引用的 SHA-256 摘要',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人',
  PRIMARY KEY (`id`),
  KEY `idx_social_provider_secret_audit_config` (`provider_config_id`,`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社交供应商密钥审计';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_social_user`
--

DROP TABLE IF EXISTS `sys_social_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_social_user` (
  `id` bigint NOT NULL COMMENT '主键 ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户 ID',
  `provider_config_id` bigint NOT NULL COMMENT '社交供应商配置ID',
  `provider_code` varchar(64) NOT NULL COMMENT '供应商目录编码',
  `provider_subject_hmac` char(64) NOT NULL COMMENT '外部 subject 的 HMAC-SHA256',
  `subject_hmac_key_version` smallint NOT NULL COMMENT 'HMAC 密钥版本',
  `provider_subject_ciphertext` text NOT NULL COMMENT '加密后的外部 subject',
  `bound_user_id` bigint NOT NULL COMMENT '标准社交绑定的本地用户 ID',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT '状态：0-解绑或禁用，1-有效',
  `user_name` varchar(255) DEFAULT NULL COMMENT '上游用户名',
  `nick_name` varchar(255) DEFAULT NULL COMMENT '上游昵称',
  `mobile` varchar(1024) DEFAULT NULL COMMENT '上游手机号密文',
  `gender` varchar(32) DEFAULT NULL COMMENT '上游性别',
  `avatar` varchar(1024) DEFAULT NULL COMMENT '上游头像',
  `location` varchar(512) DEFAULT NULL COMMENT '上游位置',
  `email` varchar(1024) DEFAULT NULL COMMENT '上游邮箱密文',
  `profile_schema_version` smallint NOT NULL DEFAULT '1' COMMENT 'profile_snapshot 的 schema 版本',
  `profile_snapshot` text COMMENT 'allowlist 脱敏后的最新 profile 快照 JSON',
  `additional` text COMMENT 'provider schema 约束的附加资料 JSON，不含原始响应',
  `profile_updated_at` datetime DEFAULT NULL COMMENT '最后一次成功刷新 profile 的时间',
  `bound_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
  `unbound_at` datetime DEFAULT NULL COMMENT '解绑时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `created_by` bigint NOT NULL DEFAULT '0' COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_social_user_standard_identity` (`provider_config_id`,`provider_subject_hmac`),
  KEY `idx_social_user_standard_user` (`tenant_id`,`bound_user_id`,`status`),
  KEY `idx_social_user_standard_config_status` (`provider_config_id`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社交用户信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_station`
--

DROP TABLE IF EXISTS `sys_station`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_station` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `type` varchar(50) DEFAULT NULL COMMENT '类型',
  `code` varchar(50) DEFAULT NULL COMMENT '编码',
  `name` varchar(100) NOT NULL COMMENT '名称',
  `org_id` bigint DEFAULT '0' COMMENT '组织ID',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `describe_` varchar(255) DEFAULT NULL COMMENT '描述',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='岗位信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_station_attribute`
--

DROP TABLE IF EXISTS `sys_station_attribute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_station_attribute` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `station_id` bigint NOT NULL COMMENT '岗位id',
  `field_type` varchar(255) NOT NULL COMMENT '字段格式类型',
  `field_code` varchar(50) NOT NULL COMMENT '字段code',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `field_value` varchar(1000) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL COMMENT '属性值',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_station_attr_station_id` (`station_id`) USING BTREE COMMENT '产品索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='岗位属性';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_station_group`
--

DROP TABLE IF EXISTS `sys_station_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_station_group` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `code` varchar(100) NOT NULL COMMENT '编码',
  `name` varchar(255) NOT NULL COMMENT '名称',
  `sort` tinyint NOT NULL COMMENT '排序',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `describe_` varchar(500) DEFAULT NULL COMMENT '描述',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_sys_station_group_code` (`tenant_id`,`code`,`is_delete`) USING BTREE COMMENT '分组编码索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='岗位组';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_template`
--

DROP TABLE IF EXISTS `sys_template`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_template` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `template_id` varchar(100) NOT NULL COMMENT '模板id',
  `template_code` varchar(100) NOT NULL COMMENT '模板code',
  `template_name` varchar(100) NOT NULL COMMENT '模板名称',
  `sort` tinyint NOT NULL COMMENT '排序',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本号',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `uk_tenant_template_code` (`tenant_id`,`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='模板配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_template_field`
--

DROP TABLE IF EXISTS `sys_template_field`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_template_field` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `template_id` varchar(100) NOT NULL COMMENT '模板id',
  `template_code` varchar(100) NOT NULL COMMENT '模版code',
  `display_name` varchar(255) NOT NULL COMMENT '显示名称',
  `field_type` varchar(255) NOT NULL COMMENT '字段类型（TXT：文本，NUM：数字，MONEY：金额，FLOAT：浮点数，DATE：日期，DATE_TIME：时间，JSON: Json对象，JSON_LIST: Json数组）',
  `field_code` varchar(50) NOT NULL COMMENT '字段key',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `default_value` varchar(255) DEFAULT NULL COMMENT '默认值',
  `is_visible` tinyint NOT NULL DEFAULT '1' COMMENT '是否可见（0：不显示，1：显示）',
  `is_unique` tinyint NOT NULL DEFAULT '1' COMMENT '是否唯一字段（0：不是，1：是）',
  `allow_edit` tinyint NOT NULL DEFAULT '1' COMMENT '是否允许编辑（0：不允许，1：允许）',
  `allow_null` varchar(255) NOT NULL DEFAULT '1' COMMENT '是否允许为空（0：不允许，1：允许）',
  `pattern_regexp` varchar(255) DEFAULT NULL COMMENT '正则表达式校验',
  `data_source` varchar(255) DEFAULT NULL COMMENT '数据来源（DICT:字典）',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='模板配置字段';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_attribute`
--

DROP TABLE IF EXISTS `sys_user_attribute`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_attribute` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `user_id` bigint NOT NULL COMMENT '用户id',
  `field_type` varchar(255) NOT NULL COMMENT '字段格式类型',
  `field_code` varchar(50) NOT NULL COMMENT '字段code',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `field_value` varchar(1000) CHARACTER SET utf8mb3 COLLATE utf8mb3_general_ci DEFAULT NULL COMMENT '属性值',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_user_attr_user_id` (`user_id`) USING BTREE COMMENT '产品索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户属性';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_consent`
--

DROP TABLE IF EXISTS `sys_user_consent`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_consent` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `terms_version` varchar(32) NOT NULL COMMENT '协议版本',
  `accepted_at` datetime NOT NULL COMMENT '同意时间',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_consent_version` (`tenant_id`,`user_id`,`terms_version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户协议同意记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_group`
--

DROP TABLE IF EXISTS `sys_user_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_group` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `group_code` varchar(255) NOT NULL COMMENT '用户组code',
  `group_name` varchar(100) NOT NULL COMMENT '用户组名称',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户组';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_role_relation`
--

DROP TABLE IF EXISTS `sys_user_role_relation`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_role_relation` (
  `id` bigint NOT NULL,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `organization_id` bigint NOT NULL COMMENT '组织ID（0-全局，>0-具体组织）',
  `relation_type` varchar(20) NOT NULL COMMENT '关联类型: role, station, enterprise',
  `relation_id` varchar(150) NOT NULL COMMENT '关联ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `tenant_id` varchar(64) NOT NULL DEFAULT '' COMMENT '租户id',
  PRIMARY KEY (`tenant_id`,`id`),
  KEY `idx_user_role_relation_user_org` (`user_id`,`organization_id`) USING BTREE,
  KEY `idx_user_role_relation_type_id` (`relation_type`,`relation_id`) USING BTREE,
  KEY `idx_user_role_relation_user_org_type` (`user_id`,`organization_id`,`relation_type`) USING BTREE,
  KEY `idx_tenant_id` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户角色关联表';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_user_verification_credential`
--

DROP TABLE IF EXISTS `sys_user_verification_credential`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_verification_credential` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `instance_id` varchar(128) NOT NULL DEFAULT 'DEFAULT' COMMENT '同类型多实例标识',
  `verification_method` varchar(32) NOT NULL COMMENT '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE',
  `status` varchar(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED/RETIRING',
  `display_name` varchar(128) DEFAULT NULL COMMENT '显示名称',
  `secret_ciphertext` text COMMENT '密钥密文',
  `secret_key_version` int DEFAULT NULL COMMENT '密钥加密版本',
  `target_ciphertext` text COMMENT '投递目标密文',
  `target_masked` varchar(255) DEFAULT NULL COMMENT '脱敏投递目标',
  `configuration_json` text COMMENT '配置JSON',
  `verified_at` datetime DEFAULT NULL COMMENT '验证时间',
  `last_used_at` datetime DEFAULT NULL COMMENT '最近使用时间',
  `failure_count` int NOT NULL DEFAULT '0' COMMENT '连续失败次数',
  `locked_until` datetime DEFAULT NULL COMMENT '锁定截止时间',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime NOT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_verification_credential` (`tenant_id`,`user_id`,`verification_method`,`instance_id`)
) ENGINE=InnoDB AUTO_INCREMENT=35 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户附加验证凭据';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_users`
--

DROP TABLE IF EXISTS `sys_users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_users` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `user_code` varchar(50) NOT NULL COMMENT '用户编号',
  `user_type` varchar(50) NOT NULL DEFAULT 'system' COMMENT '用户类型：(system:系统用户，enterprise:企业用户,third-party:第三方用户)',
  `rbac_model` varchar(255) NOT NULL COMMENT '权限模型',
  `username` varchar(128) NOT NULL COMMENT '账号',
  `name` varchar(255) NOT NULL COMMENT '用户全名',
  `nickname` varchar(255) DEFAULT NULL COMMENT '昵称',
  `password` varchar(150) NOT NULL COMMENT '密码',
  `org_id` bigint DEFAULT NULL COMMENT '组织ID',
  `email` varchar(1024) DEFAULT NULL COMMENT '邮箱密文',
  `email_verified` tinyint NOT NULL DEFAULT '0' COMMENT '邮箱验证:(0未验证,1已验证)',
  `birthdate` varchar(10) DEFAULT NULL COMMENT '生日',
  `gender` varchar(50) DEFAULT NULL COMMENT '性别',
  `phone_number` varchar(1024) DEFAULT NULL COMMENT '手机号密文',
  `phone_number_verified` tinyint NOT NULL DEFAULT '0' COMMENT '手机号验证',
  `address` varchar(4000) DEFAULT NULL COMMENT '用户邮政编码,地址一个JSON',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像',
  `position_status` tinyint NOT NULL DEFAULT '1' COMMENT '职位状态:1.在职,2.请假,3.离职',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `version` int NOT NULL DEFAULT '0' COMMENT '受保护字段乐观锁版本',
  PRIMARY KEY (`tenant_id`,`id`),
  UNIQUE KEY `idx_user_code` (`user_code`) USING BTREE COMMENT 'Code唯一索引',
  UNIQUE KEY `uq_username` (`username`,`tenant_id`,`is_delete`) USING BTREE COMMENT '租户下账户唯一索引',
  UNIQUE KEY `uk_sys_users_tenant_username` (`tenant_id`,`username`),
  KEY `un_account` (`user_code`,`name`) USING BTREE COMMENT '账户联合索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_verification_challenge`
--

DROP TABLE IF EXISTS `sys_verification_challenge`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_verification_challenge` (
  `id` varchar(64) NOT NULL COMMENT 'Challenge ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `client_id` varchar(128) NOT NULL COMMENT '客户端ID',
  `interaction_id` varchar(128) NOT NULL COMMENT '交互ID',
  `flow_session_reference` varchar(128) NOT NULL COMMENT 'Flow会话引用',
  `verification_method` varchar(32) NOT NULL COMMENT '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE',
  `proof_kind` varchar(32) NOT NULL COMMENT 'Proof类型',
  `expected_proof_hash` char(64) DEFAULT NULL COMMENT '验证码摘要',
  `delivery_target_hash` char(64) DEFAULT NULL COMMENT '投递目标摘要',
  `status` varchar(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED/LOCKED',
  `attempts` int NOT NULL DEFAULT '0' COMMENT '验证次数',
  `resend_count` int NOT NULL DEFAULT '0' COMMENT '重发次数',
  `last_sent_at` datetime DEFAULT NULL COMMENT '最近发送时间',
  `expires_at` datetime NOT NULL COMMENT '过期时间',
  `consumed_at` datetime DEFAULT NULL COMMENT '消费时间',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_verification_challenge_interaction` (`tenant_id`,`interaction_id`,`verification_method`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='附加验证Challenge';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_webauthn_challenge`
--

DROP TABLE IF EXISTS `sys_webauthn_challenge`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_webauthn_challenge` (
  `id` varchar(64) NOT NULL COMMENT 'Challenge ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `user_id` bigint DEFAULT NULL COMMENT '用户ID',
  `interaction_id` varchar(128) NOT NULL COMMENT '交互ID',
  `client_id` varchar(128) NOT NULL COMMENT '客户端ID',
  `challenge_hash` char(43) NOT NULL COMMENT 'Challenge摘要',
  `rp_id` varchar(255) NOT NULL COMMENT 'RP ID',
  `allowed_origins_snapshot` varchar(1024) NOT NULL COMMENT '允许Origin',
  `purpose` varchar(32) NOT NULL COMMENT '用途：REGISTRATION/AUTHENTICATION/VERIFICATION',
  `status` varchar(16) NOT NULL COMMENT '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED',
  `attempt_count` int NOT NULL DEFAULT '0' COMMENT '验证次数',
  `expires_at` datetime NOT NULL COMMENT '过期时间',
  `claimed_at` datetime DEFAULT NULL COMMENT '认领时间',
  `consumed_at` datetime DEFAULT NULL COMMENT '消费时间',
  `failed_at` datetime DEFAULT NULL COMMENT '失败时间',
  `failure_code` varchar(64) DEFAULT NULL COMMENT '失败分类',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `request_json` mediumtext,
  `policy_json` mediumtext,
  PRIMARY KEY (`id`),
  KEY `idx_webauthn_challenge_interaction` (`tenant_id`,`interaction_id`,`purpose`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='WebAuthn挑战记录';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_work_order`
--

DROP TABLE IF EXISTS `sys_work_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_work_order` (
  `id` bigint NOT NULL,
  `tenant_id` varchar(100) NOT NULL COMMENT '租户id',
  `order_no` varchar(100) NOT NULL COMMENT '工单编号',
  `template_id` bigint NOT NULL COMMENT '工单模板ID',
  `order_data_base` varchar(100) NOT NULL COMMENT '工单数据库',
  `template_field_id` bigint DEFAULT NULL COMMENT '工单模板字段(已弃用,使用order_params)',
  `order_field` varchar(200) DEFAULT NULL COMMENT '工单字段(已弃用,使用order_params)',
  `order_field_value` varchar(500) DEFAULT NULL COMMENT '工单字段值(已弃用,使用order_params)',
  `order_remark` text COMMENT '工单说明',
  `order_sql` text NOT NULL COMMENT '工单SQL',
  `order_status` tinyint NOT NULL DEFAULT '1' COMMENT '状态:0.待执行,1.执行成功,2.执行失败',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `order_params` text COMMENT '工单参数(JSON结构化字段值集合)',
  `operation_type` varchar(20) DEFAULT NULL COMMENT '操作类型: DELETE, UPDATE, INSERT',
  `sql_mode` varchar(20) DEFAULT NULL COMMENT 'SQL模式: STRUCTURED, CUSTOM',
  `pre_query_sql` text COMMENT '前置查询SQL（保存时模板变量已替换为实际值）',
  PRIMARY KEY (`tenant_id`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_work_order_execute_trace`
--

DROP TABLE IF EXISTS `sys_work_order_execute_trace`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_work_order_execute_trace` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) DEFAULT NULL COMMENT '租户ID',
  `work_order_id` bigint NOT NULL COMMENT '工单ID',
  `work_order_no` varchar(64) DEFAULT NULL COMMENT '工单编号',
  `order_data_base` varchar(128) DEFAULT NULL COMMENT '执行的目标数据库编码',
  `order_sql` text COMMENT '执行的SQL内容',
  `executor_name` varchar(64) DEFAULT NULL COMMENT '执行人姓名',
  `executor_phone` varchar(32) DEFAULT NULL COMMENT '执行人手机号',
  `execute_status` tinyint NOT NULL DEFAULT '0' COMMENT '执行状态:0执行中,1成功,2失败',
  `execute_duration` bigint DEFAULT NULL COMMENT '执行耗时(毫秒)',
  `error_message` text COMMENT '失败原因',
  `created_at` datetime DEFAULT NULL COMMENT '执行时间',
  PRIMARY KEY (`id`),
  KEY `idx_work_order_id` (`work_order_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单SQL执行轨迹';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_work_order_template`
--

DROP TABLE IF EXISTS `sys_work_order_template`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_work_order_template` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `code` varchar(50) NOT NULL COMMENT '模板编码',
  `name` varchar(100) NOT NULL COMMENT '模板名称',
  `content` text NOT NULL COMMENT '模板内容',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `operation_type` varchar(20) NOT NULL DEFAULT 'DELETE' COMMENT '操作类型: DELETE, UPDATE, INSERT',
  `table_name` varchar(200) DEFAULT NULL COMMENT '目标表名（结构化模式使用）',
  `sql_mode` varchar(20) NOT NULL DEFAULT 'CUSTOM' COMMENT 'SQL模式: STRUCTURED-结构化生成, CUSTOM-自定义模板',
  `pre_query_sql` text COMMENT '前置查询SQL模板（QUERY_DRIVEN模式使用），支持 #{fieldName} 占位符',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单模板';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `sys_work_order_template_field`
--

DROP TABLE IF EXISTS `sys_work_order_template_field`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_work_order_template_field` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `template_id` bigint NOT NULL COMMENT '工单模板ID',
  `field_code` varchar(50) NOT NULL COMMENT '字段key',
  `field_name` varchar(255) NOT NULL COMMENT '字段名称',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `is_delete` tinyint NOT NULL DEFAULT '0' COMMENT '删除状态（0：未删除，1：删除）',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT '0' COMMENT '创建人id',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT '0' COMMENT '更新人id',
  `field_role` varchar(20) NOT NULL DEFAULT 'WHERE' COMMENT '字段角色: WHERE-条件, SET-更新值, COLUMN-插入列',
  `field_value_type` varchar(20) NOT NULL DEFAULT 'STRING' COMMENT '字段值类型: STRING, NUMBER, DATE',
  `condition_template` varchar(500) DEFAULT NULL COMMENT '条件模板: 如 project_code IN ({values})、status = {value}',
  `sort_order` int DEFAULT '0' COMMENT '排序',
  `default_value` varchar(500) DEFAULT NULL COMMENT '默认值',
  `is_required` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否必填',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='工单模板';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_auth_page_asset`
--

DROP TABLE IF EXISTS `tenant_auth_page_asset`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_auth_page_asset` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '上传租户',
  `asset_type` varchar(16) NOT NULL COMMENT 'LOGO/BACKGROUND',
  `mime_type` varchar(32) NOT NULL COMMENT '仅 image/png,image/jpeg,image/webp',
  `content_length` bigint NOT NULL COMMENT '最大 2097152',
  `sha256` char(64) NOT NULL COMMENT '内容 SHA-256',
  `content` mediumblob NOT NULL COMMENT '认证页同源二进制内容',
  `created_at` datetime DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_tenant_auth_page_asset_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户认证页受控资产';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_auth_page_profile`
--

DROP TABLE IF EXISTS `tenant_auth_page_profile`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_auth_page_profile` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `schema_version` varchar(32) NOT NULL COMMENT '配置Schema版本',
  `config_json` mediumtext NOT NULL COMMENT '草稿配置JSON；仅允许Schema白名单字段',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PUBLISHED/DISABLED',
  `published_version` int DEFAULT NULL COMMENT '当前发布版本',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_auth_page_profile_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户认证页品牌配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_auth_page_revision`
--

DROP TABLE IF EXISTS `tenant_auth_page_revision`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_auth_page_revision` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `version` int NOT NULL COMMENT '发布版本',
  `schema_version` varchar(32) NOT NULL COMMENT '发布时采用的Schema版本',
  `snapshot_json` mediumtext NOT NULL COMMENT '发布快照JSON；规范化后的不可变配置',
  `published_by` bigint DEFAULT NULL COMMENT '发布人',
  `published_at` datetime NOT NULL COMMENT '发布时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_auth_page_revision_tenant_version` (`tenant_id`,`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户认证页品牌版本';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_email_config`
--

DROP TABLE IF EXISTS `tenant_email_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_email_config` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `smtp_host` varchar(255) DEFAULT NULL COMMENT 'SMTP地址',
  `smtp_port` int DEFAULT NULL COMMENT 'SMTP端口',
  `username` varchar(255) DEFAULT NULL COMMENT 'SMTP账号',
  `password_encrypted` varchar(512) DEFAULT NULL COMMENT 'SMTP密码信封加密密文或密钥服务引用',
  `password_key_version` varchar(64) DEFAULT NULL COMMENT '密文加密密钥版本',
  `encryption` varchar(16) DEFAULT NULL COMMENT '加密方式',
  `from_address` varchar(255) DEFAULT NULL COMMENT '发件人地址',
  `enabled` tinyint NOT NULL DEFAULT '0' COMMENT '是否启用',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户邮件配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_flow_definition`
--

DROP TABLE IF EXISTS `tenant_flow_definition`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_flow_definition` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `flow_key` varchar(64) NOT NULL COMMENT 'Flow唯一键',
  `flow_type` varchar(32) NOT NULL COMMENT 'Flow类型',
  `version` int NOT NULL DEFAULT '1' COMMENT '定义版本号',
  `status` varchar(16) NOT NULL DEFAULT 'DRAFT' COMMENT '版本发布状态',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：0否、1是',
  `current_published` tinyint DEFAULT NULL COMMENT '租户内当前生效版本标记：发布为1，其余为NULL',
  `display_name` varchar(128) DEFAULT NULL COMMENT '展示名称',
  `description` varchar(256) DEFAULT NULL COMMENT '定义描述',
  `content_hash` varchar(64) DEFAULT NULL COMMENT '定义内容哈希',
  `derived_from_default_key` varchar(64) DEFAULT NULL COMMENT '派生的平台默认Flow键',
  `derived_from_default_version` int DEFAULT NULL COMMENT '派生的平台默认Flow版本',
  `lock_version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `created_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `published_by` bigint DEFAULT NULL COMMENT '发布人ID',
  `published_at` datetime DEFAULT NULL COMMENT '发布时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_flow_ver` (`tenant_id`,`flow_key`,`version`),
  UNIQUE KEY `uk_tenant_flow_current` (`tenant_id`,`flow_type`,`current_published`),
  KEY `idx_tenant_flow_type_status` (`tenant_id`,`flow_type`,`status`),
  KEY `idx_tenant_flow_key` (`tenant_id`,`flow_key`,`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户Flow定义';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_flow_edge`
--

DROP TABLE IF EXISTS `tenant_flow_edge`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_flow_edge` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `source_flow_node_key` varchar(128) NOT NULL COMMENT '来源Flow节点键',
  `target_flow_node_key` varchar(128) DEFAULT NULL COMMENT '目标Flow节点键',
  `route_directive` varchar(32) DEFAULT NULL COMMENT '路由指令',
  `system_managed` tinyint(1) NOT NULL DEFAULT '0' COMMENT '是否系统管理：0否、1是',
  `outcome` varchar(64) NOT NULL COMMENT '来源节点执行结果',
  `label` varchar(128) DEFAULT NULL COMMENT '边展示名称',
  `sort_no` int NOT NULL DEFAULT '10' COMMENT '排序号',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_edge_route` (`flow_definition_id`,`source_flow_node_key`,`outcome`),
  KEY `idx_tenant_edge_def` (`flow_definition_id`),
  KEY `idx_tenant_edge_source` (`flow_definition_id`,`source_flow_node_key`),
  KEY `idx_tenant_edge_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户Flow系统管理结果边';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_flow_execution`
--

DROP TABLE IF EXISTS `tenant_flow_execution`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_flow_execution` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `task_id` varchar(64) NOT NULL COMMENT '任务组件ID',
  `flow_node_key` varchar(64) NOT NULL COMMENT 'Flow节点键',
  `requirement` varchar(16) NOT NULL DEFAULT 'REQUIRED' COMMENT '执行要求',
  `condition_evaluator_id` varchar(128) DEFAULT NULL COMMENT '条件求值器ID',
  `config` text COMMENT '节点配置JSON',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_exec_key` (`flow_definition_id`,`flow_node_key`),
  KEY `idx_tenant_exec_def` (`flow_definition_id`),
  KEY `idx_tenant_exec_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户Flow执行节点';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_flow_group`
--

DROP TABLE IF EXISTS `tenant_flow_group`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_flow_group` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `flow_definition_id` bigint NOT NULL COMMENT 'Flow定义ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `group_key` varchar(64) NOT NULL COMMENT '组稳定键',
  `group_type` varchar(16) NOT NULL DEFAULT 'SUBFLOW' COMMENT '组类型：GROUP/SUBFLOW',
  `requirement` varchar(16) NOT NULL COMMENT '组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL',
  `condition_evaluator_id` varchar(128) DEFAULT NULL COMMENT '组级条件评估器ID',
  `parent_group_key` varchar(64) DEFAULT NULL COMMENT '父组键（第一期为空）',
  `member_flow_node_keys` varchar(2048) NOT NULL COMMENT '有序成员执行键，逗号分隔',
  `sort_no` int NOT NULL DEFAULT '0' COMMENT '组展示顺序',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_flow_group` (`flow_definition_id`,`group_key`),
  KEY `idx_tenant_flow_group_def` (`flow_definition_id`),
  KEY `idx_tenant_flow_group_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户 Flow 组定义';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_flow_selection`
--

DROP TABLE IF EXISTS `tenant_flow_selection`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_flow_selection` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `flow_type` varchar(32) NOT NULL COMMENT 'Flow类型',
  `selection_mode` varchar(32) NOT NULL DEFAULT 'INHERIT_DEFAULT' COMMENT '选择模式',
  `custom_flow_key` varchar(64) DEFAULT NULL COMMENT '自定义Flow键',
  `lock_version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `changed_by` bigint DEFAULT NULL COMMENT '变更人ID',
  `changed_at` datetime DEFAULT NULL COMMENT '变更时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_flow_sel` (`tenant_id`,`flow_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户Flow选择状态';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_info`
--

DROP TABLE IF EXISTS `tenant_info`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_info` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(128) NOT NULL COMMENT '租户id',
  `name` varchar(128) NOT NULL COMMENT '名称',
  `address` varchar(255) DEFAULT NULL COMMENT '地址',
  `access_url` varchar(255) DEFAULT NULL COMMENT '访问地址',
  `contact` varchar(255) DEFAULT NULL COMMENT '联系人',
  `email` varchar(255) DEFAULT NULL COMMENT '邮箱',
  `phone_number` varchar(20) DEFAULT NULL COMMENT '手机号',
  `expiration_date_time` datetime DEFAULT NULL COMMENT '过期时间',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态 0禁用,1启用',
  `created_at` datetime NOT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_interaction_frontend`
--

DROP TABLE IF EXISTS `tenant_interaction_frontend`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_interaction_frontend` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '租户ID',
  `frontend_app_id` varchar(64) COLLATE utf8mb4_bin NOT NULL COMMENT '前端应用ID',
  `status` varchar(16) COLLATE utf8mb4_bin NOT NULL DEFAULT 'DRAFT' COMMENT '绑定状态：DRAFT、PUBLISHED、DISABLED',
  `published_version` int DEFAULT NULL COMMENT '发布版本',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime(3) DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime(3) DEFAULT NULL COMMENT '更新时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_interaction_frontend_tenant` (`tenant_id`),
  KEY `idx_tenant_interaction_frontend_app_id` (`frontend_app_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='租户交互页前端绑定';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_login_policy`
--

DROP TABLE IF EXISTS `tenant_login_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_login_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `registration_mode` varchar(32) NOT NULL DEFAULT 'DISABLED' COMMENT '注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED',
  `allowed_login_methods` varchar(256) NOT NULL DEFAULT 'password' COMMENT '允许登录方式，逗号分隔',
  `registration_methods` varchar(128) NOT NULL DEFAULT 'email' COMMENT '允许注册验证方式，逗号分隔',
  `registration_user_type` varchar(32) NOT NULL DEFAULT 'system' COMMENT '公开注册用户类型：master 或 system，非 master 租户仅允许 system',
  `password_reset_enabled` tinyint NOT NULL DEFAULT '0' COMMENT '是否允许密码重置',
  `password_reset_methods` varchar(128) NOT NULL DEFAULT 'email' COMMENT '允许密码重置验证方式，逗号分隔',
  `remember_me_enabled` tinyint NOT NULL DEFAULT '0' COMMENT '是否允许记住我',
  `remember_me_max_age_seconds` int NOT NULL DEFAULT '0' COMMENT '记住我最长会话秒数；0 表示关闭',
  `revoke_sessions_after_reset` tinyint NOT NULL DEFAULT '1' COMMENT '密码重置后是否撤销既有会话',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_login_policy_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户登录策略';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_passkey_config`
--

DROP TABLE IF EXISTS `tenant_passkey_config`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_passkey_config` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `enabled` tinyint NOT NULL DEFAULT '0' COMMENT '是否启用（0-禁用，1-启用）',
  `rp_id` varchar(255) NOT NULL COMMENT 'WebAuthn RP ID；由部署可信域派生',
  `origins` varchar(1024) NOT NULL COMMENT '逗号分隔的精确 origin；由部署可信域派生',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_passkey_config_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户PasskeyRP配置';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `tenant_sso_policy`
--

DROP TABLE IF EXISTS `tenant_sso_policy`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `tenant_sso_policy` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `tenant_id` varchar(64) NOT NULL COMMENT '租户ID',
  `idle_timeout_seconds` int NOT NULL COMMENT '空闲超时秒数',
  `max_lifetime_seconds` int NOT NULL COMMENT '最大生命周期秒数',
  `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用SSO 0否/1是',
  `created_at` datetime DEFAULT NULL COMMENT '创建时间',
  `created_by` bigint DEFAULT NULL COMMENT '创建人',
  `updated_at` datetime DEFAULT NULL COMMENT '更新时间',
  `updated_by` bigint DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_sso_policy_tenant` (`tenant_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='租户SSO策略';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `undo_log`
--

DROP TABLE IF EXISTS `undo_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `undo_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `branch_id` bigint NOT NULL,
  `xid` varchar(100) NOT NULL,
  `context` varchar(128) NOT NULL,
  `rollback_info` longblob NOT NULL,
  `log_status` int NOT NULL,
  `log_created` datetime NOT NULL,
  `log_modified` datetime NOT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `ux_undo_log` (`xid`,`branch_id`) USING BTREE,
  KEY `idx_log_created` (`log_created`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=36 DEFAULT CHARSET=utf8mb3;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping routines for database 'apollo_admin'
--
/*!50003 DROP FUNCTION IF EXISTS `find_in_set_multiple` */;
/*!50003 SET @saved_cs_client      = @@character_set_client */ ;
/*!50003 SET @saved_cs_results     = @@character_set_results */ ;
/*!50003 SET @saved_col_connection = @@collation_connection */ ;
/*!50003 SET character_set_client  = utf8mb4 */ ;
/*!50003 SET character_set_results = utf8mb4 */ ;
/*!50003 SET collation_connection  = utf8mb4_general_ci */ ;
/*!50003 SET @saved_sql_mode       = @@sql_mode */ ;
/*!50003 SET sql_mode              = 'STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_ENGINE_SUBSTITUTION' */ ;
DELIMITER ;;
CREATE FUNCTION `find_in_set_multiple`(str_list VARCHAR(255), search_str VARCHAR(255)) RETURNS int
    DETERMINISTIC
BEGIN
    DECLARE pos INT DEFAULT 1;          -- 当前查找的起始位置
    DECLARE result INT DEFAULT 0;       -- 默认返回的匹配结果false
    DECLARE current_str VARCHAR(255);   -- 当前字符串
    DECLARE comma_pos INT;              -- 逗号的位置
    DECLARE length_long INT DEFAULT 0;            -- 字符串长度
    
    -- 去除数据库中字段为空的数据
    SET length_long = ISNULL(str_list);
    IF length_long = 1  THEN
        set pos = 0;
    END IF;
    
    WHILE pos > 0 DO
        SET comma_pos = INSTR(str_list, ',');   -- 查找逗号的位置
        IF comma_pos = 0 THEN                   -- 如果没有逗号，那么字符串就是全部的字符串
            SET current_str = str_list;
            SET pos = 0;
        ELSE
            SET current_str = SUBSTRING(str_list, 1, comma_pos - 1);    -- 截取逗号之前的字符串
            SET str_list = SUBSTRING(str_list, comma_pos + 1);
        END IF;

        -- 如果当前字符串存在于搜索的字符串中，设置结果为1，结束循环
        IF FIND_IN_SET(current_str, search_str) > 0 THEN
            SET result = 1;
            SET pos = 0;
        END IF;
    END WHILE;

    RETURN result;
END ;;
DELIMITER ;
/*!50003 SET sql_mode              = @saved_sql_mode */ ;
/*!50003 SET character_set_client  = @saved_cs_client */ ;
/*!50003 SET character_set_results = @saved_cs_results */ ;
/*!50003 SET collation_connection  = @saved_col_connection */ ;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-10-14  6:14:41
