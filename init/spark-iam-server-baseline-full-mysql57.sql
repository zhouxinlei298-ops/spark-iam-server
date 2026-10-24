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
-- Dumping data for table `auto_segment_sequence`
--

LOCK TABLES `auto_segment_sequence` WRITE;
/*!40000 ALTER TABLE `auto_segment_sequence` DISABLE KEYS */;
INSERT INTO `auto_segment_sequence` VALUES (1,'menu',100,1,'菜单','2022-03-14 00:49:09','2022-03-14 00:49:09'),(2,'organization',100,1,'组织','2021-04-05 20:21:05','2021-04-05 20:21:05'),(3,'area',100,1,'地区','2021-04-05 20:21:05','2021-04-05 20:21:05'),(4,'application',102,1,'应用','2024-04-26 17:48:02','2024-04-26 17:48:02');
/*!40000 ALTER TABLE `auto_segment_sequence` ENABLE KEYS */;
UNLOCK TABLES;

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
  KEY `idx_app_name` (`app_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='应用信息';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_application`
--

LOCK TABLES `sys_application` WRITE;
/*!40000 ALTER TABLE `sys_application` DISABLE KEYS */;
INSERT INTO `sys_application` VALUES (1788507665060640000,'master','master','e3BLxCeFOdQawc7SVo7iXs4SX9a27ixcEw1HZuK8','Authing cloud','http://localhost:3000/','https://sparkzxl.oss-cn-hangzhou.aliyuncs.com/base/application-icon.png','server','Authing cloud 身份认证',1,0,'2024-05-15 14:34:35',1248084109452902400,'2026-10-06 11:24:58',1248084109452902400);
/*!40000 ALTER TABLE `sys_application` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_client`
--

LOCK TABLES `sys_application_client` WRITE;
/*!40000 ALTER TABLE `sys_application_client` DISABLE KEYS */;
INSERT INTO `sys_application_client` VALUES (1788507665186170000,'master','master','oidc','http://localhost:3000/api/bff/callback','http://localhost:3000/api/bff/logout-callback',1,'Authing cloud 身份认证','address email openid phone profile','authorization_code refresh_token','code','code',600,86400,86400,2592000,0,1,'S256',0,0,'2024-05-15 14:34:35',1248084109452902400,'2026-10-09 08:12:15',0);
/*!40000 ALTER TABLE `sys_application_client` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_client_flow_binding`
--

LOCK TABLES `sys_application_client_flow_binding` WRITE;
/*!40000 ALTER TABLE `sys_application_client_flow_binding` DISABLE KEYS */;
INSERT INTO `sys_application_client_flow_binding` VALUES (29,'master','master','browser','INHERIT_TENANT',NULL,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51',0),(58,'master','master','direct-grant','INHERIT_TENANT',NULL,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51',0);
/*!40000 ALTER TABLE `sys_application_client_flow_binding` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_client_policy`
--

LOCK TABLES `sys_application_client_policy` WRITE;
/*!40000 ALTER TABLE `sys_application_client_policy` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_application_client_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_client_scope`
--

LOCK TABLES `sys_application_client_scope` WRITE;
/*!40000 ALTER TABLE `sys_application_client_scope` DISABLE KEYS */;
INSERT INTO `sys_application_client_scope` VALUES (141,'master','master','openid',0,NULL,NULL),(142,'master','master','profile',0,NULL,NULL),(143,'master','master','email',0,NULL,NULL),(144,'master','master','phone',0,NULL,NULL),(145,'master','master','address',0,NULL,NULL);
/*!40000 ALTER TABLE `sys_application_client_scope` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_client_secret`
--

LOCK TABLES `sys_application_client_secret` WRITE;
/*!40000 ALTER TABLE `sys_application_client_secret` DISABLE KEYS */;
INSERT INTO `sys_application_client_secret` (`id`, `tenant_id`, `app_id`, `secret_hash`, `secret_hint`, `status`, `expires_at`, `issued_at`, `created_by`, `created_at`, `updated_by`, `updated_at`) VALUES (29,'master','master','{sha256}3772f4a28929975a1474f7ad5750ade8136097fa10fc88efbccc7c5f12943151',NULL,'ACTIVE',NULL,'2026-09-07 08:47:29',NULL,'2026-09-07 08:47:29',NULL,NULL);
/*!40000 ALTER TABLE `sys_application_client_secret` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_mfa`
--

LOCK TABLES `sys_application_mfa` WRITE;
/*!40000 ALTER TABLE `sys_application_mfa` DISABLE KEYS */;
INSERT INTO `sys_application_mfa` VALUES (1788507665303910000,'master','master','login',NULL,NULL,NULL,NULL,NULL,NULL,NULL,0,'2024-05-15 14:34:36',1248084109452902400,'2024-05-15 14:34:36',1248084109452902400);
/*!40000 ALTER TABLE `sys_application_mfa` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_resource`
--

LOCK TABLES `sys_application_resource` WRITE;
/*!40000 ALTER TABLE `sys_application_resource` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_application_resource` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_scope`
--

LOCK TABLES `sys_application_scope` WRITE;
/*!40000 ALTER TABLE `sys_application_scope` DISABLE KEYS */;
INSERT INTO `sys_application_scope` VALUES (1790632418424710000,'master','master','授权全部','all',1,1,0,'2024-05-15 14:36:52',1248084109452902400,'2024-05-15 14:36:52',1248084109452902400);
/*!40000 ALTER TABLE `sys_application_scope` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_scope_data`
--

LOCK TABLES `sys_application_scope_data` WRITE;
/*!40000 ALTER TABLE `sys_application_scope_data` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_application_scope_data` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_scope_user`
--

LOCK TABLES `sys_application_scope_user` WRITE;
/*!40000 ALTER TABLE `sys_application_scope_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_application_scope_user` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_security_policy`
--

LOCK TABLES `sys_application_security_policy` WRITE;
/*!40000 ALTER TABLE `sys_application_security_policy` DISABLE KEYS */;
INSERT INTO `sys_application_security_policy` VALUES (1788507665060640000,'master','master',5,5,900,900,NULL,NULL,'2026-09-07 08:47:17',0,'2026-09-07 08:47:17',0);
/*!40000 ALTER TABLE `sys_application_security_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_token_policy`
--

LOCK TABLES `sys_application_token_policy` WRITE;
/*!40000 ALTER TABLE `sys_application_token_policy` DISABLE KEYS */;
INSERT INTO `sys_application_token_policy` VALUES (2107012386882867202,'master','master',86400,2592000,600,86400,'2026-10-05 12:30:36',NULL,NULL,NULL);
/*!40000 ALTER TABLE `sys_application_token_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_application_verification_policy`
--

LOCK TABLES `sys_application_verification_policy` WRITE;
/*!40000 ALTER TABLE `sys_application_verification_policy` DISABLE KEYS */;
INSERT INTO `sys_application_verification_policy` VALUES (1788507665303910000,'master','master',0,'TWO_FACTOR','ALWAYS',NULL,'TOTP','TOTP',0,NULL,'urn:spark-iam:acr:mfa',0,'2026-09-13 15:05:15','2026-10-07 15:10:19',NULL,NULL);
/*!40000 ALTER TABLE `sys_application_verification_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_area`
--

LOCK TABLES `sys_area` WRITE;
/*!40000 ALTER TABLE `sys_area` DISABLE KEYS */;
INSERT INTO `sys_area` VALUES (1,'110000','北京市','0',1,'110000000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,1248084109452902400),(2,'110100','市辖区','110000',2,'110100000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(3,'110101','东城区','110100',3,'110101000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(4,'110102','西城区','110100',3,'110102000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(5,'110105','朝阳区','110100',3,'110105000000',2,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(6,'110106','丰台区','110100',3,'110106000000',3,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(7,'110107','石景山区','110100',3,'110107000000',4,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(8,'110108','海淀区','110100',3,'110108000000',5,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(9,'110109','门头沟区','110100',3,'110109000000',6,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(10,'110111','房山区','110100',3,'110111000000',7,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(11,'110112','通州区','110100',3,'110112000000',8,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(12,'110113','顺义区','110100',3,'110113000000',9,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(13,'110114','昌平区','110100',3,'110114000000',10,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(14,'110115','大兴区','110100',3,'110115000000',11,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(15,'110116','怀柔区','110100',3,'110116000000',12,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(16,'110117','平谷区','110100',3,'110117000000',13,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(17,'110118','密云区','110100',3,'110118000000',14,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(18,'110119','延庆区','110100',3,'110119000000',15,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(19,'120000','天津市','0',1,'120000000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(20,'120100','市辖区','120000',2,'120100000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(21,'120101','和平区','120100',3,'120101000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(22,'120102','河东区','120100',3,'120102000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(23,'120103','河西区','120100',3,'120103000000',2,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(24,'120104','南开区','120100',3,'120104000000',3,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(25,'120105','河北区','120100',3,'120105000000',4,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(26,'120106','红桥区','120100',3,'120106000000',5,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(27,'120110','东丽区','120100',3,'120110000000',6,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(28,'120111','西青区','120100',3,'120111000000',7,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(29,'120112','津南区','120100',3,'120112000000',8,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(30,'120113','北辰区','120100',3,'120113000000',9,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(31,'120114','武清区','120100',3,'120114000000',10,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(32,'120115','宝坻区','120100',3,'120115000000',11,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(33,'120116','滨海新区','120100',3,'120116000000',12,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(34,'120117','宁河区','120100',3,'120117000000',13,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(35,'120118','静海区','120100',3,'120118000000',14,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(36,'120119','蓟州区','120100',3,'120119000000',15,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(37,'130000','河北省','0',1,'130000000000',2,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(38,'130100','石家庄市','130000',2,'130100000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(39,'130101','市辖区','130100',3,'130101000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(40,'130102','长安区','130100',3,'130102000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(41,'130104','桥西区','130100',3,'130104000000',2,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(42,'130105','新华区','130100',3,'130105000000',3,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(43,'130107','井陉矿区','130100',3,'130107000000',4,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(44,'130108','裕华区','130100',3,'130108000000',5,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(45,'130109','藁城区','130100',3,'130109000000',6,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(46,'130110','鹿泉区','130100',3,'130110000000',7,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(47,'130111','栾城区','130100',3,'130111000000',8,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(48,'130121','井陉县','130100',3,'130121000000',9,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(49,'130123','正定县','130100',3,'130123000000',10,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(50,'130125','行唐县','130100',3,'130125000000',11,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(51,'130126','灵寿县','130100',3,'130126000000',12,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(52,'130127','高邑县','130100',3,'130127000000',13,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(53,'130128','深泽县','130100',3,'130128000000',14,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(54,'130129','赞皇县','130100',3,'130129000000',15,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(55,'130130','无极县','130100',3,'130130000000',16,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(56,'130131','平山县','130100',3,'130131000000',17,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(57,'130132','元氏县','130100',3,'130132000000',18,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(58,'130133','赵县','130100',3,'130133000000',19,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(59,'130171','石家庄高新技术产业开发区','130100',3,'130171000000',20,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(60,'130172','石家庄循环化工园区','130100',3,'130172000000',21,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(61,'130181','辛集市','130100',3,'130181000000',22,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(62,'130183','晋州市','130100',3,'130183000000',23,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(63,'130184','新乐市','130100',3,'130184000000',24,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(64,'130200','唐山市','130000',2,'130200000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(65,'130201','市辖区','130200',3,'130201000000',0,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(66,'130202','路南区','130200',3,'130202000000',1,0,0,1,'2024-01-23 14:23:25',NULL,NULL,NULL),(67,'130203','路北区','130200',3,'130203000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(68,'130204','古冶区','130200',3,'130204000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(69,'130205','开平区','130200',3,'130205000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(70,'130207','丰南区','130200',3,'130207000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(71,'130208','丰润区','130200',3,'130208000000',6,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(72,'130209','曹妃甸区','130200',3,'130209000000',7,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(73,'130224','滦南县','130200',3,'130224000000',8,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(74,'130225','乐亭县','130200',3,'130225000000',9,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(75,'130227','迁西县','130200',3,'130227000000',10,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(76,'130229','玉田县','130200',3,'130229000000',11,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(77,'130271','河北唐山芦台经济开发区','130200',3,'130271000000',12,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(78,'130272','唐山市汉沽管理区','130200',3,'130272000000',13,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(79,'130273','唐山高新技术产业开发区','130200',3,'130273000000',14,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(80,'130274','河北唐山海港经济开发区','130200',3,'130274000000',15,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(81,'130281','遵化市','130200',3,'130281000000',16,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(82,'130283','迁安市','130200',3,'130283000000',17,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(83,'130284','滦州市','130200',3,'130284000000',18,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(84,'130300','秦皇岛市','130000',2,'130300000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(85,'130301','市辖区','130300',3,'130301000000',0,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(86,'130302','海港区','130300',3,'130302000000',1,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(87,'130303','山海关区','130300',3,'130303000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(88,'130304','北戴河区','130300',3,'130304000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(89,'130306','抚宁区','130300',3,'130306000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(90,'130321','青龙满族自治县','130300',3,'130321000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(91,'130322','昌黎县','130300',3,'130322000000',6,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(92,'130324','卢龙县','130300',3,'130324000000',7,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(93,'130371','秦皇岛市经济技术开发区','130300',3,'130371000000',8,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(94,'130372','北戴河新区','130300',3,'130372000000',9,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(95,'130400','邯郸市','130000',2,'130400000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(96,'130401','市辖区','130400',3,'130401000000',0,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(97,'130402','邯山区','130400',3,'130402000000',1,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(98,'130403','丛台区','130400',3,'130403000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(99,'130404','复兴区','130400',3,'130404000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(100,'130406','峰峰矿区','130400',3,'130406000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(101,'130407','肥乡区','130400',3,'130407000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(102,'130408','永年区','130400',3,'130408000000',6,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(103,'130423','临漳县','130400',3,'130423000000',7,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(104,'130424','成安县','130400',3,'130424000000',8,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(105,'130425','大名县','130400',3,'130425000000',9,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(106,'130426','涉县','130400',3,'130426000000',10,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(107,'130427','磁县','130400',3,'130427000000',11,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(108,'130430','邱县','130400',3,'130430000000',12,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(109,'130431','鸡泽县','130400',3,'130431000000',13,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(110,'130432','广平县','130400',3,'130432000000',14,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(111,'130433','馆陶县','130400',3,'130433000000',15,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(112,'130434','魏县','130400',3,'130434000000',16,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(113,'130435','曲周县','130400',3,'130435000000',17,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(114,'130471','邯郸经济技术开发区','130400',3,'130471000000',18,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(115,'130473','邯郸冀南新区','130400',3,'130473000000',19,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(116,'130481','武安市','130400',3,'130481000000',20,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(117,'130500','邢台市','130000',2,'130500000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(118,'130501','市辖区','130500',3,'130501000000',0,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(119,'130502','襄都区','130500',3,'130502000000',1,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(120,'130503','信都区','130500',3,'130503000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(121,'130505','任泽区','130500',3,'130505000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(122,'130506','南和区','130500',3,'130506000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(123,'130522','临城县','130500',3,'130522000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(124,'130523','内丘县','130500',3,'130523000000',6,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(125,'130524','柏乡县','130500',3,'130524000000',7,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(126,'130525','隆尧县','130500',3,'130525000000',8,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(127,'130528','宁晋县','130500',3,'130528000000',9,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(128,'130529','巨鹿县','130500',3,'130529000000',10,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(129,'130530','新河县','130500',3,'130530000000',11,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(130,'130531','广宗县','130500',3,'130531000000',12,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(131,'130532','平乡县','130500',3,'130532000000',13,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(132,'130533','威县','130500',3,'130533000000',14,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(133,'130534','清河县','130500',3,'130534000000',15,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(134,'130535','临西县','130500',3,'130535000000',16,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(135,'130571','河北邢台经济开发区','130500',3,'130571000000',17,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(136,'130581','南宫市','130500',3,'130581000000',18,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(137,'130582','沙河市','130500',3,'130582000000',19,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(138,'130600','保定市','130000',2,'130600000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(139,'130601','市辖区','130600',3,'130601000000',0,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(140,'130602','竞秀区','130600',3,'130602000000',1,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(141,'130606','莲池区','130600',3,'130606000000',2,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(142,'130607','满城区','130600',3,'130607000000',3,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(143,'130608','清苑区','130600',3,'130608000000',4,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(144,'130609','徐水区','130600',3,'130609000000',5,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(145,'130623','涞水县','130600',3,'130623000000',6,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(146,'130624','阜平县','130600',3,'130624000000',7,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(147,'130626','定兴县','130600',3,'130626000000',8,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(148,'130627','唐县','130600',3,'130627000000',9,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(149,'130628','高阳县','130600',3,'130628000000',10,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(150,'130629','容城县','130600',3,'130629000000',11,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(151,'130630','涞源县','130600',3,'130630000000',12,0,0,1,'2024-01-23 14:23:26',NULL,NULL,NULL),(152,'130631','望都县','130600',3,'130631000000',13,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(153,'130632','安新县','130600',3,'130632000000',14,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(154,'130633','易县','130600',3,'130633000000',15,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(155,'130634','曲阳县','130600',3,'130634000000',16,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(156,'130635','蠡县','130600',3,'130635000000',17,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(157,'130636','顺平县','130600',3,'130636000000',18,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(158,'130637','博野县','130600',3,'130637000000',19,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(159,'130638','雄县','130600',3,'130638000000',20,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(160,'130671','保定高新技术产业开发区','130600',3,'130671000000',21,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(161,'130672','保定白沟新城','130600',3,'130672000000',22,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(162,'130681','涿州市','130600',3,'130681000000',23,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(163,'130682','定州市','130600',3,'130682000000',24,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(164,'130683','安国市','130600',3,'130683000000',25,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(165,'130684','高碑店市','130600',3,'130684000000',26,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(166,'130700','张家口市','130000',2,'130700000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(167,'130701','市辖区','130700',3,'130701000000',0,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(168,'130702','桥东区','130700',3,'130702000000',1,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(169,'130703','桥西区','130700',3,'130703000000',2,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(170,'130705','宣化区','130700',3,'130705000000',3,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(171,'130706','下花园区','130700',3,'130706000000',4,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(172,'130708','万全区','130700',3,'130708000000',5,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(173,'130709','崇礼区','130700',3,'130709000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(174,'130722','张北县','130700',3,'130722000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(175,'130723','康保县','130700',3,'130723000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(176,'130724','沽源县','130700',3,'130724000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(177,'130725','尚义县','130700',3,'130725000000',10,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(178,'130726','蔚县','130700',3,'130726000000',11,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(179,'130727','阳原县','130700',3,'130727000000',12,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(180,'130728','怀安县','130700',3,'130728000000',13,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(181,'130730','怀来县','130700',3,'130730000000',14,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(182,'130731','涿鹿县','130700',3,'130731000000',15,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(183,'130732','赤城县','130700',3,'130732000000',16,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(184,'130771','张家口经济开发区','130700',3,'130771000000',17,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(185,'130772','张家口市察北管理区','130700',3,'130772000000',18,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(186,'130773','张家口市塞北管理区','130700',3,'130773000000',19,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(187,'130800','承德市','130000',2,'130800000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(188,'130801','市辖区','130800',3,'130801000000',0,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(189,'130802','双桥区','130800',3,'130802000000',1,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(190,'130803','双滦区','130800',3,'130803000000',2,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(191,'130804','鹰手营子矿区','130800',3,'130804000000',3,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(192,'130821','承德县','130800',3,'130821000000',4,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(193,'130822','兴隆县','130800',3,'130822000000',5,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(194,'130824','滦平县','130800',3,'130824000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(195,'130825','隆化县','130800',3,'130825000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(196,'130826','丰宁满族自治县','130800',3,'130826000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(197,'130827','宽城满族自治县','130800',3,'130827000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(198,'130828','围场满族蒙古族自治县','130800',3,'130828000000',10,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(199,'130871','承德高新技术产业开发区','130800',3,'130871000000',11,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(200,'130881','平泉市','130800',3,'130881000000',12,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(201,'130900','沧州市','130000',2,'130900000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(202,'130901','市辖区','130900',3,'130901000000',0,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(203,'130902','新华区','130900',3,'130902000000',1,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(204,'130903','运河区','130900',3,'130903000000',2,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(205,'130921','沧县','130900',3,'130921000000',3,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(206,'130922','青县','130900',3,'130922000000',4,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(207,'130923','东光县','130900',3,'130923000000',5,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(208,'130924','海兴县','130900',3,'130924000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(209,'130925','盐山县','130900',3,'130925000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(210,'130926','肃宁县','130900',3,'130926000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(211,'130927','南皮县','130900',3,'130927000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(212,'130928','吴桥县','130900',3,'130928000000',10,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(213,'130929','献县','130900',3,'130929000000',11,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(214,'130930','孟村回族自治县','130900',3,'130930000000',12,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(215,'130971','河北沧州经济开发区','130900',3,'130971000000',13,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(216,'130972','沧州高新技术产业开发区','130900',3,'130972000000',14,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(217,'130973','沧州渤海新区','130900',3,'130973000000',15,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(218,'130981','泊头市','130900',3,'130981000000',16,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(219,'130982','任丘市','130900',3,'130982000000',17,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(220,'130983','黄骅市','130900',3,'130983000000',18,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(221,'130984','河间市','130900',3,'130984000000',19,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(222,'131000','廊坊市','130000',2,'131000000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(223,'131001','市辖区','131000',3,'131001000000',0,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(224,'131002','安次区','131000',3,'131002000000',1,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(225,'131003','广阳区','131000',3,'131003000000',2,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(226,'131022','固安县','131000',3,'131022000000',3,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(227,'131023','永清县','131000',3,'131023000000',4,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(228,'131024','香河县','131000',3,'131024000000',5,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(229,'131025','大城县','131000',3,'131025000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(230,'131026','文安县','131000',3,'131026000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(231,'131028','大厂回族自治县','131000',3,'131028000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(232,'131071','廊坊经济技术开发区','131000',3,'131071000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(233,'131081','霸州市','131000',3,'131081000000',10,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(234,'131082','三河市','131000',3,'131082000000',11,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(235,'131100','衡水市','130000',2,'131100000000',10,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(236,'131101','市辖区','131100',3,'131101000000',0,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(237,'131102','桃城区','131100',3,'131102000000',1,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(238,'131103','冀州区','131100',3,'131103000000',2,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(239,'131121','枣强县','131100',3,'131121000000',3,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(240,'131122','武邑县','131100',3,'131122000000',4,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(241,'131123','武强县','131100',3,'131123000000',5,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(242,'131124','饶阳县','131100',3,'131124000000',6,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(243,'131125','安平县','131100',3,'131125000000',7,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(244,'131126','故城县','131100',3,'131126000000',8,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(245,'131127','景县','131100',3,'131127000000',9,0,0,1,'2024-01-23 14:23:27',NULL,NULL,NULL),(246,'131128','阜城县','131100',3,'131128000000',10,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(247,'131171','河北衡水高新技术产业开发区','131100',3,'131171000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(248,'131172','衡水滨湖新区','131100',3,'131172000000',12,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(249,'131182','深州市','131100',3,'131182000000',13,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(250,'133100','雄安新区','130000',2,'133100000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(251,'140000','山西省','0',1,'140000000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(252,'140100','太原市','140000',2,'140100000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(253,'140101','市辖区','140100',3,'140101000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(254,'140105','小店区','140100',3,'140105000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(255,'140106','迎泽区','140100',3,'140106000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(256,'140107','杏花岭区','140100',3,'140107000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(257,'140108','尖草坪区','140100',3,'140108000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(258,'140109','万柏林区','140100',3,'140109000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(259,'140110','晋源区','140100',3,'140110000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(260,'140121','清徐县','140100',3,'140121000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(261,'140122','阳曲县','140100',3,'140122000000',8,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(262,'140123','娄烦县','140100',3,'140123000000',9,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(263,'140171','山西转型综合改革示范区','140100',3,'140171000000',10,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(264,'140181','古交市','140100',3,'140181000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(265,'140200','大同市','140000',2,'140200000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(266,'140201','市辖区','140200',3,'140201000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(267,'140212','新荣区','140200',3,'140212000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(268,'140213','平城区','140200',3,'140213000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(269,'140214','云冈区','140200',3,'140214000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(270,'140215','云州区','140200',3,'140215000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(271,'140221','阳高县','140200',3,'140221000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(272,'140222','天镇县','140200',3,'140222000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(273,'140223','广灵县','140200',3,'140223000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(274,'140224','灵丘县','140200',3,'140224000000',8,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(275,'140225','浑源县','140200',3,'140225000000',9,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(276,'140226','左云县','140200',3,'140226000000',10,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(277,'140271','山西大同经济开发区','140200',3,'140271000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(278,'140300','阳泉市','140000',2,'140300000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(279,'140301','市辖区','140300',3,'140301000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(280,'140302','城区','140300',3,'140302000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(281,'140303','矿区','140300',3,'140303000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(282,'140311','郊区','140300',3,'140311000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(283,'140321','平定县','140300',3,'140321000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(284,'140322','盂县','140300',3,'140322000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(285,'140400','长治市','140000',2,'140400000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(286,'140401','市辖区','140400',3,'140401000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(287,'140403','潞州区','140400',3,'140403000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(288,'140404','上党区','140400',3,'140404000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(289,'140405','屯留区','140400',3,'140405000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(290,'140406','潞城区','140400',3,'140406000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(291,'140423','襄垣县','140400',3,'140423000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(292,'140425','平顺县','140400',3,'140425000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(293,'140426','黎城县','140400',3,'140426000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(294,'140427','壶关县','140400',3,'140427000000',8,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(295,'140428','长子县','140400',3,'140428000000',9,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(296,'140429','武乡县','140400',3,'140429000000',10,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(297,'140430','沁县','140400',3,'140430000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(298,'140431','沁源县','140400',3,'140431000000',12,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(299,'140500','晋城市','140000',2,'140500000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(300,'140501','市辖区','140500',3,'140501000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(301,'140502','城区','140500',3,'140502000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(302,'140521','沁水县','140500',3,'140521000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(303,'140522','阳城县','140500',3,'140522000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(304,'140524','陵川县','140500',3,'140524000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(305,'140525','泽州县','140500',3,'140525000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(306,'140581','高平市','140500',3,'140581000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(307,'140600','朔州市','140000',2,'140600000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(308,'140601','市辖区','140600',3,'140601000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(309,'140602','朔城区','140600',3,'140602000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(310,'140603','平鲁区','140600',3,'140603000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(311,'140621','山阴县','140600',3,'140621000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(312,'140622','应县','140600',3,'140622000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(313,'140623','右玉县','140600',3,'140623000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(314,'140671','山西朔州经济开发区','140600',3,'140671000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(315,'140681','怀仁市','140600',3,'140681000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(316,'140700','晋中市','140000',2,'140700000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(317,'140701','市辖区','140700',3,'140701000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(318,'140702','榆次区','140700',3,'140702000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(319,'140703','太谷区','140700',3,'140703000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(320,'140721','榆社县','140700',3,'140721000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(321,'140722','左权县','140700',3,'140722000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(322,'140723','和顺县','140700',3,'140723000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(323,'140724','昔阳县','140700',3,'140724000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(324,'140725','寿阳县','140700',3,'140725000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(325,'140727','祁县','140700',3,'140727000000',8,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(326,'140728','平遥县','140700',3,'140728000000',9,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(327,'140729','灵石县','140700',3,'140729000000',10,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(328,'140781','介休市','140700',3,'140781000000',11,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(329,'140800','运城市','140000',2,'140800000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(330,'140801','市辖区','140800',3,'140801000000',0,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(331,'140802','盐湖区','140800',3,'140802000000',1,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(332,'140821','临猗县','140800',3,'140821000000',2,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(333,'140822','万荣县','140800',3,'140822000000',3,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(334,'140823','闻喜县','140800',3,'140823000000',4,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(335,'140824','稷山县','140800',3,'140824000000',5,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(336,'140825','新绛县','140800',3,'140825000000',6,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(337,'140826','绛县','140800',3,'140826000000',7,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(338,'140827','垣曲县','140800',3,'140827000000',8,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(339,'140828','夏县','140800',3,'140828000000',9,0,0,1,'2024-01-23 14:23:28',NULL,NULL,NULL),(340,'140829','平陆县','140800',3,'140829000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(341,'140830','芮城县','140800',3,'140830000000',11,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(342,'140881','永济市','140800',3,'140881000000',12,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(343,'140882','河津市','140800',3,'140882000000',13,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(344,'140900','忻州市','140000',2,'140900000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(345,'140901','市辖区','140900',3,'140901000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(346,'140902','忻府区','140900',3,'140902000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(347,'140921','定襄县','140900',3,'140921000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(348,'140922','五台县','140900',3,'140922000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(349,'140923','代县','140900',3,'140923000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(350,'140924','繁峙县','140900',3,'140924000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(351,'140925','宁武县','140900',3,'140925000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(352,'140926','静乐县','140900',3,'140926000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(353,'140927','神池县','140900',3,'140927000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(354,'140928','五寨县','140900',3,'140928000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(355,'140929','岢岚县','140900',3,'140929000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(356,'140930','河曲县','140900',3,'140930000000',11,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(357,'140931','保德县','140900',3,'140931000000',12,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(358,'140932','偏关县','140900',3,'140932000000',13,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(359,'140971','五台山风景名胜区','140900',3,'140971000000',14,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(360,'140981','原平市','140900',3,'140981000000',15,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(361,'141000','临汾市','140000',2,'141000000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(362,'141001','市辖区','141000',3,'141001000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(363,'141002','尧都区','141000',3,'141002000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(364,'141021','曲沃县','141000',3,'141021000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(365,'141022','翼城县','141000',3,'141022000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(366,'141023','襄汾县','141000',3,'141023000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(367,'141024','洪洞县','141000',3,'141024000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(368,'141025','古县','141000',3,'141025000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(369,'141026','安泽县','141000',3,'141026000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(370,'141027','浮山县','141000',3,'141027000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(371,'141028','吉县','141000',3,'141028000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(372,'141029','乡宁县','141000',3,'141029000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(373,'141030','大宁县','141000',3,'141030000000',11,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(374,'141031','隰县','141000',3,'141031000000',12,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(375,'141032','永和县','141000',3,'141032000000',13,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(376,'141033','蒲县','141000',3,'141033000000',14,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(377,'141034','汾西县','141000',3,'141034000000',15,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(378,'141081','侯马市','141000',3,'141081000000',16,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(379,'141082','霍州市','141000',3,'141082000000',17,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(380,'141100','吕梁市','140000',2,'141100000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(381,'141101','市辖区','141100',3,'141101000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(382,'141102','离石区','141100',3,'141102000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(383,'141121','文水县','141100',3,'141121000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(384,'141122','交城县','141100',3,'141122000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(385,'141123','兴县','141100',3,'141123000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(386,'141124','临县','141100',3,'141124000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(387,'141125','柳林县','141100',3,'141125000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(388,'141126','石楼县','141100',3,'141126000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(389,'141127','岚县','141100',3,'141127000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(390,'141128','方山县','141100',3,'141128000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(391,'141129','中阳县','141100',3,'141129000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(392,'141130','交口县','141100',3,'141130000000',11,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(393,'141181','孝义市','141100',3,'141181000000',12,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(394,'141182','汾阳市','141100',3,'141182000000',13,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(395,'150000','内蒙古自治区','0',1,'150000000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(396,'150100','呼和浩特市','150000',2,'150100000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(397,'150101','市辖区','150100',3,'150101000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(398,'150102','新城区','150100',3,'150102000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(399,'150103','回民区','150100',3,'150103000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(400,'150104','玉泉区','150100',3,'150104000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(401,'150105','赛罕区','150100',3,'150105000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(402,'150121','土默特左旗','150100',3,'150121000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(403,'150122','托克托县','150100',3,'150122000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(404,'150123','和林格尔县','150100',3,'150123000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(405,'150124','清水河县','150100',3,'150124000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(406,'150125','武川县','150100',3,'150125000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(407,'150172','呼和浩特经济技术开发区','150100',3,'150172000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(408,'150200','包头市','150000',2,'150200000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(409,'150201','市辖区','150200',3,'150201000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(410,'150202','东河区','150200',3,'150202000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(411,'150203','昆都仑区','150200',3,'150203000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(412,'150204','青山区','150200',3,'150204000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(413,'150205','石拐区','150200',3,'150205000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(414,'150206','白云鄂博矿区','150200',3,'150206000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(415,'150207','九原区','150200',3,'150207000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(416,'150221','土默特右旗','150200',3,'150221000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(417,'150222','固阳县','150200',3,'150222000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(418,'150223','达尔罕茂明安联合旗','150200',3,'150223000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(419,'150271','包头稀土高新技术产业开发区','150200',3,'150271000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(420,'150300','乌海市','150000',2,'150300000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(421,'150301','市辖区','150300',3,'150301000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(422,'150302','海勃湾区','150300',3,'150302000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(423,'150303','海南区','150300',3,'150303000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(424,'150304','乌达区','150300',3,'150304000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(425,'150400','赤峰市','150000',2,'150400000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(426,'150401','市辖区','150400',3,'150401000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(427,'150402','红山区','150400',3,'150402000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(428,'150403','元宝山区','150400',3,'150403000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(429,'150404','松山区','150400',3,'150404000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(430,'150421','阿鲁科尔沁旗','150400',3,'150421000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(431,'150422','巴林左旗','150400',3,'150422000000',5,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(432,'150423','巴林右旗','150400',3,'150423000000',6,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(433,'150424','林西县','150400',3,'150424000000',7,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(434,'150425','克什克腾旗','150400',3,'150425000000',8,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(435,'150426','翁牛特旗','150400',3,'150426000000',9,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(436,'150428','喀喇沁旗','150400',3,'150428000000',10,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(437,'150429','宁城县','150400',3,'150429000000',11,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(438,'150430','敖汉旗','150400',3,'150430000000',12,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(439,'150500','通辽市','150000',2,'150500000000',4,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(440,'150501','市辖区','150500',3,'150501000000',0,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(441,'150502','科尔沁区','150500',3,'150502000000',1,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(442,'150521','科尔沁左翼中旗','150500',3,'150521000000',2,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(443,'150522','科尔沁左翼后旗','150500',3,'150522000000',3,0,0,1,'2024-01-23 14:23:29',NULL,NULL,NULL),(444,'150523','开鲁县','150500',3,'150523000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(445,'150524','库伦旗','150500',3,'150524000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(446,'150525','奈曼旗','150500',3,'150525000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(447,'150526','扎鲁特旗','150500',3,'150526000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(448,'150571','通辽经济技术开发区','150500',3,'150571000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(449,'150581','霍林郭勒市','150500',3,'150581000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(450,'150600','鄂尔多斯市','150000',2,'150600000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(451,'150601','市辖区','150600',3,'150601000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(452,'150602','东胜区','150600',3,'150602000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(453,'150603','康巴什区','150600',3,'150603000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(454,'150621','达拉特旗','150600',3,'150621000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(455,'150622','准格尔旗','150600',3,'150622000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(456,'150623','鄂托克前旗','150600',3,'150623000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(457,'150624','鄂托克旗','150600',3,'150624000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(458,'150625','杭锦旗','150600',3,'150625000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(459,'150626','乌审旗','150600',3,'150626000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(460,'150627','伊金霍洛旗','150600',3,'150627000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(461,'150700','呼伦贝尔市','150000',2,'150700000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(462,'150701','市辖区','150700',3,'150701000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(463,'150702','海拉尔区','150700',3,'150702000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(464,'150703','扎赉诺尔区','150700',3,'150703000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(465,'150721','阿荣旗','150700',3,'150721000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(466,'150722','莫力达瓦达斡尔族自治旗','150700',3,'150722000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(467,'150723','鄂伦春自治旗','150700',3,'150723000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(468,'150724','鄂温克族自治旗','150700',3,'150724000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(469,'150725','陈巴尔虎旗','150700',3,'150725000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(470,'150726','新巴尔虎左旗','150700',3,'150726000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(471,'150727','新巴尔虎右旗','150700',3,'150727000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(472,'150781','满洲里市','150700',3,'150781000000',10,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(473,'150782','牙克石市','150700',3,'150782000000',11,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(474,'150783','扎兰屯市','150700',3,'150783000000',12,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(475,'150784','额尔古纳市','150700',3,'150784000000',13,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(476,'150785','根河市','150700',3,'150785000000',14,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(477,'150800','巴彦淖尔市','150000',2,'150800000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(478,'150801','市辖区','150800',3,'150801000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(479,'150802','临河区','150800',3,'150802000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(480,'150821','五原县','150800',3,'150821000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(481,'150822','磴口县','150800',3,'150822000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(482,'150823','乌拉特前旗','150800',3,'150823000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(483,'150824','乌拉特中旗','150800',3,'150824000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(484,'150825','乌拉特后旗','150800',3,'150825000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(485,'150826','杭锦后旗','150800',3,'150826000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(486,'150900','乌兰察布市','150000',2,'150900000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(487,'150901','市辖区','150900',3,'150901000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(488,'150902','集宁区','150900',3,'150902000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(489,'150921','卓资县','150900',3,'150921000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(490,'150922','化德县','150900',3,'150922000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(491,'150923','商都县','150900',3,'150923000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(492,'150924','兴和县','150900',3,'150924000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(493,'150925','凉城县','150900',3,'150925000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(494,'150926','察哈尔右翼前旗','150900',3,'150926000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(495,'150927','察哈尔右翼中旗','150900',3,'150927000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(496,'150928','察哈尔右翼后旗','150900',3,'150928000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(497,'150929','四子王旗','150900',3,'150929000000',10,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(498,'150981','丰镇市','150900',3,'150981000000',11,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(499,'152200','兴安盟','150000',2,'152200000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(500,'152201','乌兰浩特市','152200',3,'152201000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(501,'152202','阿尔山市','152200',3,'152202000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(502,'152221','科尔沁右翼前旗','152200',3,'152221000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(503,'152222','科尔沁右翼中旗','152200',3,'152222000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(504,'152223','扎赉特旗','152200',3,'152223000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(505,'152224','突泉县','152200',3,'152224000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(506,'152500','锡林郭勒盟','150000',2,'152500000000',10,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(507,'152501','二连浩特市','152500',3,'152501000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(508,'152502','锡林浩特市','152500',3,'152502000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(509,'152522','阿巴嘎旗','152500',3,'152522000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(510,'152523','苏尼特左旗','152500',3,'152523000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(511,'152524','苏尼特右旗','152500',3,'152524000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(512,'152525','东乌珠穆沁旗','152500',3,'152525000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(513,'152526','西乌珠穆沁旗','152500',3,'152526000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(514,'152527','太仆寺旗','152500',3,'152527000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(515,'152528','镶黄旗','152500',3,'152528000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(516,'152529','正镶白旗','152500',3,'152529000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(517,'152530','正蓝旗','152500',3,'152530000000',10,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(518,'152531','多伦县','152500',3,'152531000000',11,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(519,'152571','乌拉盖管理区管委会','152500',3,'152571000000',12,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(520,'152900','阿拉善盟','150000',2,'152900000000',11,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(521,'152921','阿拉善左旗','152900',3,'152921000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(522,'152922','阿拉善右旗','152900',3,'152922000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(523,'152923','额济纳旗','152900',3,'152923000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(524,'152971','内蒙古阿拉善高新技术产业开发区','152900',3,'152971000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(525,'210000','辽宁省','0',1,'210000000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(526,'210100','沈阳市','210000',2,'210100000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(527,'210101','市辖区','210100',3,'210101000000',0,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(528,'210102','和平区','210100',3,'210102000000',1,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(529,'210103','沈河区','210100',3,'210103000000',2,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(530,'210104','大东区','210100',3,'210104000000',3,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(531,'210105','皇姑区','210100',3,'210105000000',4,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(532,'210106','铁西区','210100',3,'210106000000',5,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(533,'210111','苏家屯区','210100',3,'210111000000',6,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(534,'210112','浑南区','210100',3,'210112000000',7,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(535,'210113','沈北新区','210100',3,'210113000000',8,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(536,'210114','于洪区','210100',3,'210114000000',9,0,0,1,'2024-01-23 14:23:30',NULL,NULL,NULL),(537,'210115','辽中区','210100',3,'210115000000',10,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(538,'210123','康平县','210100',3,'210123000000',11,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(539,'210124','法库县','210100',3,'210124000000',12,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(540,'210181','新民市','210100',3,'210181000000',13,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(541,'210200','大连市','210000',2,'210200000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(542,'210201','市辖区','210200',3,'210201000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(543,'210202','中山区','210200',3,'210202000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(544,'210203','西岗区','210200',3,'210203000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(545,'210204','沙河口区','210200',3,'210204000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(546,'210211','甘井子区','210200',3,'210211000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(547,'210212','旅顺口区','210200',3,'210212000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(548,'210213','金州区','210200',3,'210213000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(549,'210214','普兰店区','210200',3,'210214000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(550,'210224','长海县','210200',3,'210224000000',8,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(551,'210281','瓦房店市','210200',3,'210281000000',9,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(552,'210283','庄河市','210200',3,'210283000000',10,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(553,'210300','鞍山市','210000',2,'210300000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(554,'210301','市辖区','210300',3,'210301000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(555,'210302','铁东区','210300',3,'210302000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(556,'210303','铁西区','210300',3,'210303000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(557,'210304','立山区','210300',3,'210304000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(558,'210311','千山区','210300',3,'210311000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(559,'210321','台安县','210300',3,'210321000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(560,'210323','岫岩满族自治县','210300',3,'210323000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(561,'210381','海城市','210300',3,'210381000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(562,'210400','抚顺市','210000',2,'210400000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(563,'210401','市辖区','210400',3,'210401000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(564,'210402','新抚区','210400',3,'210402000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(565,'210403','东洲区','210400',3,'210403000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(566,'210404','望花区','210400',3,'210404000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(567,'210411','顺城区','210400',3,'210411000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(568,'210421','抚顺县','210400',3,'210421000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(569,'210422','新宾满族自治县','210400',3,'210422000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(570,'210423','清原满族自治县','210400',3,'210423000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(571,'210500','本溪市','210000',2,'210500000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(572,'210501','市辖区','210500',3,'210501000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(573,'210502','平山区','210500',3,'210502000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(574,'210503','溪湖区','210500',3,'210503000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(575,'210504','明山区','210500',3,'210504000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(576,'210505','南芬区','210500',3,'210505000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(577,'210521','本溪满族自治县','210500',3,'210521000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(578,'210522','桓仁满族自治县','210500',3,'210522000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(579,'210600','丹东市','210000',2,'210600000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(580,'210601','市辖区','210600',3,'210601000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(581,'210602','元宝区','210600',3,'210602000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(582,'210603','振兴区','210600',3,'210603000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(583,'210604','振安区','210600',3,'210604000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(584,'210624','宽甸满族自治县','210600',3,'210624000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(585,'210681','东港市','210600',3,'210681000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(586,'210682','凤城市','210600',3,'210682000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(587,'210700','锦州市','210000',2,'210700000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(588,'210701','市辖区','210700',3,'210701000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(589,'210702','古塔区','210700',3,'210702000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(590,'210703','凌河区','210700',3,'210703000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(591,'210711','太和区','210700',3,'210711000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(592,'210726','黑山县','210700',3,'210726000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(593,'210727','义县','210700',3,'210727000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(594,'210781','凌海市','210700',3,'210781000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(595,'210782','北镇市','210700',3,'210782000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(596,'210800','营口市','210000',2,'210800000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(597,'210801','市辖区','210800',3,'210801000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(598,'210802','站前区','210800',3,'210802000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(599,'210803','西市区','210800',3,'210803000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(600,'210804','鲅鱼圈区','210800',3,'210804000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(601,'210811','老边区','210800',3,'210811000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(602,'210881','盖州市','210800',3,'210881000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(603,'210882','大石桥市','210800',3,'210882000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(604,'210900','阜新市','210000',2,'210900000000',8,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(605,'210901','市辖区','210900',3,'210901000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(606,'210902','海州区','210900',3,'210902000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(607,'210903','新邱区','210900',3,'210903000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(608,'210904','太平区','210900',3,'210904000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(609,'210905','清河门区','210900',3,'210905000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(610,'210911','细河区','210900',3,'210911000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(611,'210921','阜新蒙古族自治县','210900',3,'210921000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(612,'210922','彰武县','210900',3,'210922000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(613,'211000','辽阳市','210000',2,'211000000000',9,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(614,'211001','市辖区','211000',3,'211001000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(615,'211002','白塔区','211000',3,'211002000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(616,'211003','文圣区','211000',3,'211003000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(617,'211004','宏伟区','211000',3,'211004000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(618,'211005','弓长岭区','211000',3,'211005000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(619,'211011','太子河区','211000',3,'211011000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(620,'211021','辽阳县','211000',3,'211021000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(621,'211081','灯塔市','211000',3,'211081000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(622,'211100','盘锦市','210000',2,'211100000000',10,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(623,'211101','市辖区','211100',3,'211101000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(624,'211102','双台子区','211100',3,'211102000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(625,'211103','兴隆台区','211100',3,'211103000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(626,'211104','大洼区','211100',3,'211104000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(627,'211122','盘山县','211100',3,'211122000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(628,'211200','铁岭市','210000',2,'211200000000',11,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(629,'211201','市辖区','211200',3,'211201000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(630,'211202','银州区','211200',3,'211202000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(631,'211204','清河区','211200',3,'211204000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(632,'211221','铁岭县','211200',3,'211221000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(633,'211223','西丰县','211200',3,'211223000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(634,'211224','昌图县','211200',3,'211224000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(635,'211281','调兵山市','211200',3,'211281000000',6,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(636,'211282','开原市','211200',3,'211282000000',7,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(637,'211300','朝阳市','210000',2,'211300000000',12,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(638,'211301','市辖区','211300',3,'211301000000',0,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(639,'211302','双塔区','211300',3,'211302000000',1,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(640,'211303','龙城区','211300',3,'211303000000',2,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(641,'211321','朝阳县','211300',3,'211321000000',3,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(642,'211322','建平县','211300',3,'211322000000',4,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(643,'211324','喀喇沁左翼蒙古族自治县','211300',3,'211324000000',5,0,0,1,'2024-01-23 14:23:31',NULL,NULL,NULL),(644,'211381','北票市','211300',3,'211381000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(645,'211382','凌源市','211300',3,'211382000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(646,'211400','葫芦岛市','210000',2,'211400000000',13,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(647,'211401','市辖区','211400',3,'211401000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(648,'211402','连山区','211400',3,'211402000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(649,'211403','龙港区','211400',3,'211403000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(650,'211404','南票区','211400',3,'211404000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(651,'211421','绥中县','211400',3,'211421000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(652,'211422','建昌县','211400',3,'211422000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(653,'211481','兴城市','211400',3,'211481000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(654,'220000','吉林省','0',1,'220000000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(655,'220100','长春市','220000',2,'220100000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(656,'220101','市辖区','220100',3,'220101000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(657,'220102','南关区','220100',3,'220102000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(658,'220103','宽城区','220100',3,'220103000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(659,'220104','朝阳区','220100',3,'220104000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(660,'220105','二道区','220100',3,'220105000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(661,'220106','绿园区','220100',3,'220106000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(662,'220112','双阳区','220100',3,'220112000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(663,'220113','九台区','220100',3,'220113000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(664,'220122','农安县','220100',3,'220122000000',8,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(665,'220171','长春经济技术开发区','220100',3,'220171000000',9,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(666,'220172','长春净月高新技术产业开发区','220100',3,'220172000000',10,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(667,'220173','长春高新技术产业开发区','220100',3,'220173000000',11,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(668,'220174','长春汽车经济技术开发区','220100',3,'220174000000',12,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(669,'220182','榆树市','220100',3,'220182000000',13,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(670,'220183','德惠市','220100',3,'220183000000',14,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(671,'220184','公主岭市','220100',3,'220184000000',15,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(672,'220200','吉林市','220000',2,'220200000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(673,'220201','市辖区','220200',3,'220201000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(674,'220202','昌邑区','220200',3,'220202000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(675,'220203','龙潭区','220200',3,'220203000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(676,'220204','船营区','220200',3,'220204000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(677,'220211','丰满区','220200',3,'220211000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(678,'220221','永吉县','220200',3,'220221000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(679,'220271','吉林经济开发区','220200',3,'220271000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(680,'220272','吉林高新技术产业开发区','220200',3,'220272000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(681,'220273','吉林中国新加坡食品区','220200',3,'220273000000',8,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(682,'220281','蛟河市','220200',3,'220281000000',9,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(683,'220282','桦甸市','220200',3,'220282000000',10,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(684,'220283','舒兰市','220200',3,'220283000000',11,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(685,'220284','磐石市','220200',3,'220284000000',12,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(686,'220300','四平市','220000',2,'220300000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(687,'220301','市辖区','220300',3,'220301000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(688,'220302','铁西区','220300',3,'220302000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(689,'220303','铁东区','220300',3,'220303000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(690,'220322','梨树县','220300',3,'220322000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(691,'220323','伊通满族自治县','220300',3,'220323000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(692,'220382','双辽市','220300',3,'220382000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(693,'220400','辽源市','220000',2,'220400000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(694,'220401','市辖区','220400',3,'220401000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(695,'220402','龙山区','220400',3,'220402000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(696,'220403','西安区','220400',3,'220403000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(697,'220421','东丰县','220400',3,'220421000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(698,'220422','东辽县','220400',3,'220422000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(699,'220500','通化市','220000',2,'220500000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(700,'220501','市辖区','220500',3,'220501000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(701,'220502','东昌区','220500',3,'220502000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(702,'220503','二道江区','220500',3,'220503000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(703,'220521','通化县','220500',3,'220521000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(704,'220523','辉南县','220500',3,'220523000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(705,'220524','柳河县','220500',3,'220524000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(706,'220581','梅河口市','220500',3,'220581000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(707,'220582','集安市','220500',3,'220582000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(708,'220600','白山市','220000',2,'220600000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(709,'220601','市辖区','220600',3,'220601000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(710,'220602','浑江区','220600',3,'220602000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(711,'220605','江源区','220600',3,'220605000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(712,'220621','抚松县','220600',3,'220621000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(713,'220622','靖宇县','220600',3,'220622000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(714,'220623','长白朝鲜族自治县','220600',3,'220623000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(715,'220681','临江市','220600',3,'220681000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(716,'220700','松原市','220000',2,'220700000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(717,'220701','市辖区','220700',3,'220701000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(718,'220702','宁江区','220700',3,'220702000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(719,'220721','前郭尔罗斯蒙古族自治县','220700',3,'220721000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(720,'220722','长岭县','220700',3,'220722000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(721,'220723','乾安县','220700',3,'220723000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(722,'220771','吉林松原经济开发区','220700',3,'220771000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(723,'220781','扶余市','220700',3,'220781000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(724,'220800','白城市','220000',2,'220800000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(725,'220801','市辖区','220800',3,'220801000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(726,'220802','洮北区','220800',3,'220802000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(727,'220821','镇赉县','220800',3,'220821000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(728,'220822','通榆县','220800',3,'220822000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(729,'220871','吉林白城经济开发区','220800',3,'220871000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(730,'220881','洮南市','220800',3,'220881000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(731,'220882','大安市','220800',3,'220882000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(732,'222400','延边朝鲜族自治州','220000',2,'222400000000',8,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(733,'222401','延吉市','222400',3,'222401000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(734,'222402','图们市','222400',3,'222402000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(735,'222403','敦化市','222400',3,'222403000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(736,'222404','珲春市','222400',3,'222404000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(737,'222405','龙井市','222400',3,'222405000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(738,'222406','和龙市','222400',3,'222406000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(739,'222424','汪清县','222400',3,'222424000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(740,'222426','安图县','222400',3,'222426000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(741,'230000','黑龙江省','0',1,'230000000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(742,'230100','哈尔滨市','230000',2,'230100000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(743,'230101','市辖区','230100',3,'230101000000',0,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(744,'230102','道里区','230100',3,'230102000000',1,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(745,'230103','南岗区','230100',3,'230103000000',2,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(746,'230104','道外区','230100',3,'230104000000',3,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(747,'230108','平房区','230100',3,'230108000000',4,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(748,'230109','松北区','230100',3,'230109000000',5,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(749,'230110','香坊区','230100',3,'230110000000',6,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(750,'230111','呼兰区','230100',3,'230111000000',7,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(751,'230112','阿城区','230100',3,'230112000000',8,0,0,1,'2024-01-23 14:23:32',NULL,NULL,NULL),(752,'230113','双城区','230100',3,'230113000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(753,'230123','依兰县','230100',3,'230123000000',10,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(754,'230124','方正县','230100',3,'230124000000',11,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(755,'230125','宾县','230100',3,'230125000000',12,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(756,'230126','巴彦县','230100',3,'230126000000',13,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(757,'230127','木兰县','230100',3,'230127000000',14,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(758,'230128','通河县','230100',3,'230128000000',15,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(759,'230129','延寿县','230100',3,'230129000000',16,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(760,'230183','尚志市','230100',3,'230183000000',17,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(761,'230184','五常市','230100',3,'230184000000',18,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(762,'230200','齐齐哈尔市','230000',2,'230200000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(763,'230201','市辖区','230200',3,'230201000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(764,'230202','龙沙区','230200',3,'230202000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(765,'230203','建华区','230200',3,'230203000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(766,'230204','铁锋区','230200',3,'230204000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(767,'230205','昂昂溪区','230200',3,'230205000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(768,'230206','富拉尔基区','230200',3,'230206000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(769,'230207','碾子山区','230200',3,'230207000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(770,'230208','梅里斯达斡尔族区','230200',3,'230208000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(771,'230221','龙江县','230200',3,'230221000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(772,'230223','依安县','230200',3,'230223000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(773,'230224','泰来县','230200',3,'230224000000',10,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(774,'230225','甘南县','230200',3,'230225000000',11,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(775,'230227','富裕县','230200',3,'230227000000',12,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(776,'230229','克山县','230200',3,'230229000000',13,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(777,'230230','克东县','230200',3,'230230000000',14,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(778,'230231','拜泉县','230200',3,'230231000000',15,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(779,'230281','讷河市','230200',3,'230281000000',16,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(780,'230300','鸡西市','230000',2,'230300000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(781,'230301','市辖区','230300',3,'230301000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(782,'230302','鸡冠区','230300',3,'230302000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(783,'230303','恒山区','230300',3,'230303000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(784,'230304','滴道区','230300',3,'230304000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(785,'230305','梨树区','230300',3,'230305000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(786,'230306','城子河区','230300',3,'230306000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(787,'230307','麻山区','230300',3,'230307000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(788,'230321','鸡东县','230300',3,'230321000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(789,'230381','虎林市','230300',3,'230381000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(790,'230382','密山市','230300',3,'230382000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(791,'230400','鹤岗市','230000',2,'230400000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(792,'230401','市辖区','230400',3,'230401000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(793,'230402','向阳区','230400',3,'230402000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(794,'230403','工农区','230400',3,'230403000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(795,'230404','南山区','230400',3,'230404000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(796,'230405','兴安区','230400',3,'230405000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(797,'230406','东山区','230400',3,'230406000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(798,'230407','兴山区','230400',3,'230407000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(799,'230421','萝北县','230400',3,'230421000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(800,'230422','绥滨县','230400',3,'230422000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(801,'230500','双鸭山市','230000',2,'230500000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(802,'230501','市辖区','230500',3,'230501000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(803,'230502','尖山区','230500',3,'230502000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(804,'230503','岭东区','230500',3,'230503000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(805,'230505','四方台区','230500',3,'230505000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(806,'230506','宝山区','230500',3,'230506000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(807,'230521','集贤县','230500',3,'230521000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(808,'230522','友谊县','230500',3,'230522000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(809,'230523','宝清县','230500',3,'230523000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(810,'230524','饶河县','230500',3,'230524000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(811,'230600','大庆市','230000',2,'230600000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(812,'230601','市辖区','230600',3,'230601000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(813,'230602','萨尔图区','230600',3,'230602000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(814,'230603','龙凤区','230600',3,'230603000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(815,'230604','让胡路区','230600',3,'230604000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(816,'230605','红岗区','230600',3,'230605000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(817,'230606','大同区','230600',3,'230606000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(818,'230621','肇州县','230600',3,'230621000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(819,'230622','肇源县','230600',3,'230622000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(820,'230623','林甸县','230600',3,'230623000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(821,'230624','杜尔伯特蒙古族自治县','230600',3,'230624000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(822,'230671','大庆高新技术产业开发区','230600',3,'230671000000',10,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(823,'230700','伊春市','230000',2,'230700000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(824,'230701','市辖区','230700',3,'230701000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(825,'230717','伊美区','230700',3,'230717000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(826,'230718','乌翠区','230700',3,'230718000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(827,'230719','友好区','230700',3,'230719000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(828,'230722','嘉荫县','230700',3,'230722000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(829,'230723','汤旺县','230700',3,'230723000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(830,'230724','丰林县','230700',3,'230724000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(831,'230725','大箐山县','230700',3,'230725000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(832,'230726','南岔县','230700',3,'230726000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(833,'230751','金林区','230700',3,'230751000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(834,'230781','铁力市','230700',3,'230781000000',10,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(835,'230800','佳木斯市','230000',2,'230800000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(836,'230801','市辖区','230800',3,'230801000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(837,'230803','向阳区','230800',3,'230803000000',1,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(838,'230804','前进区','230800',3,'230804000000',2,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(839,'230805','东风区','230800',3,'230805000000',3,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(840,'230811','郊区','230800',3,'230811000000',4,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(841,'230822','桦南县','230800',3,'230822000000',5,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(842,'230826','桦川县','230800',3,'230826000000',6,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(843,'230828','汤原县','230800',3,'230828000000',7,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(844,'230881','同江市','230800',3,'230881000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(845,'230882','富锦市','230800',3,'230882000000',9,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(846,'230883','抚远市','230800',3,'230883000000',10,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(847,'230900','七台河市','230000',2,'230900000000',8,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(848,'230901','市辖区','230900',3,'230901000000',0,0,0,1,'2024-01-23 14:23:33',NULL,NULL,NULL),(849,'230902','新兴区','230900',3,'230902000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(850,'230903','桃山区','230900',3,'230903000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(851,'230904','茄子河区','230900',3,'230904000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(852,'230921','勃利县','230900',3,'230921000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(853,'231000','牡丹江市','230000',2,'231000000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(854,'231001','市辖区','231000',3,'231001000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(855,'231002','东安区','231000',3,'231002000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(856,'231003','阳明区','231000',3,'231003000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(857,'231004','爱民区','231000',3,'231004000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(858,'231005','西安区','231000',3,'231005000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(859,'231025','林口县','231000',3,'231025000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(860,'231081','绥芬河市','231000',3,'231081000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(861,'231083','海林市','231000',3,'231083000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(862,'231084','宁安市','231000',3,'231084000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(863,'231085','穆棱市','231000',3,'231085000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(864,'231086','东宁市','231000',3,'231086000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(865,'231100','黑河市','230000',2,'231100000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(866,'231101','市辖区','231100',3,'231101000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(867,'231102','爱辉区','231100',3,'231102000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(868,'231123','逊克县','231100',3,'231123000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(869,'231124','孙吴县','231100',3,'231124000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(870,'231181','北安市','231100',3,'231181000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(871,'231182','五大连池市','231100',3,'231182000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(872,'231183','嫩江市','231100',3,'231183000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(873,'231200','绥化市','230000',2,'231200000000',11,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(874,'231201','市辖区','231200',3,'231201000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(875,'231202','北林区','231200',3,'231202000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(876,'231221','望奎县','231200',3,'231221000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(877,'231222','兰西县','231200',3,'231222000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(878,'231223','青冈县','231200',3,'231223000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(879,'231224','庆安县','231200',3,'231224000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(880,'231225','明水县','231200',3,'231225000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(881,'231226','绥棱县','231200',3,'231226000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(882,'231281','安达市','231200',3,'231281000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(883,'231282','肇东市','231200',3,'231282000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(884,'231283','海伦市','231200',3,'231283000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(885,'232700','大兴安岭地区','230000',2,'232700000000',12,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(886,'232701','漠河市','232700',3,'232701000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(887,'232721','呼玛县','232700',3,'232721000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(888,'232722','塔河县','232700',3,'232722000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(889,'232761','加格达奇区','232700',3,'232761000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(890,'232762','松岭区','232700',3,'232762000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(891,'232763','新林区','232700',3,'232763000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(892,'232764','呼中区','232700',3,'232764000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(893,'310000','上海市','0',1,'310000000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(894,'310100','市辖区','310000',2,'310100000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(895,'310101','黄浦区','310100',3,'310101000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(896,'310104','徐汇区','310100',3,'310104000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(897,'310105','长宁区','310100',3,'310105000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(898,'310106','静安区','310100',3,'310106000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(899,'310107','普陀区','310100',3,'310107000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(900,'310109','虹口区','310100',3,'310109000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(901,'310110','杨浦区','310100',3,'310110000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(902,'310112','闵行区','310100',3,'310112000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(903,'310113','宝山区','310100',3,'310113000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(904,'310114','嘉定区','310100',3,'310114000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(905,'310115','浦东新区','310100',3,'310115000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(906,'310116','金山区','310100',3,'310116000000',11,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(907,'310117','松江区','310100',3,'310117000000',12,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(908,'310118','青浦区','310100',3,'310118000000',13,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(909,'310120','奉贤区','310100',3,'310120000000',14,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(910,'310151','崇明区','310100',3,'310151000000',15,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(911,'320000','江苏省','0',1,'320000000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(912,'320100','南京市','320000',2,'320100000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(913,'320101','市辖区','320100',3,'320101000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(914,'320102','玄武区','320100',3,'320102000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(915,'320104','秦淮区','320100',3,'320104000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(916,'320105','建邺区','320100',3,'320105000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(917,'320106','鼓楼区','320100',3,'320106000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(918,'320111','浦口区','320100',3,'320111000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(919,'320113','栖霞区','320100',3,'320113000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(920,'320114','雨花台区','320100',3,'320114000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(921,'320115','江宁区','320100',3,'320115000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(922,'320116','六合区','320100',3,'320116000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(923,'320117','溧水区','320100',3,'320117000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(924,'320118','高淳区','320100',3,'320118000000',11,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(925,'320200','无锡市','320000',2,'320200000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(926,'320201','市辖区','320200',3,'320201000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(927,'320205','锡山区','320200',3,'320205000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(928,'320206','惠山区','320200',3,'320206000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(929,'320211','滨湖区','320200',3,'320211000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(930,'320213','梁溪区','320200',3,'320213000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(931,'320214','新吴区','320200',3,'320214000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(932,'320281','江阴市','320200',3,'320281000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(933,'320282','宜兴市','320200',3,'320282000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(934,'320300','徐州市','320000',2,'320300000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(935,'320301','市辖区','320300',3,'320301000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(936,'320302','鼓楼区','320300',3,'320302000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(937,'320303','云龙区','320300',3,'320303000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(938,'320305','贾汪区','320300',3,'320305000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(939,'320311','泉山区','320300',3,'320311000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(940,'320312','铜山区','320300',3,'320312000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(941,'320321','丰县','320300',3,'320321000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(942,'320322','沛县','320300',3,'320322000000',7,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(943,'320324','睢宁县','320300',3,'320324000000',8,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(944,'320371','徐州经济技术开发区','320300',3,'320371000000',9,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(945,'320381','新沂市','320300',3,'320381000000',10,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(946,'320382','邳州市','320300',3,'320382000000',11,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(947,'320400','常州市','320000',2,'320400000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(948,'320401','市辖区','320400',3,'320401000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(949,'320402','天宁区','320400',3,'320402000000',1,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(950,'320404','钟楼区','320400',3,'320404000000',2,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(951,'320411','新北区','320400',3,'320411000000',3,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(952,'320412','武进区','320400',3,'320412000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(953,'320413','金坛区','320400',3,'320413000000',5,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(954,'320481','溧阳市','320400',3,'320481000000',6,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(955,'320500','苏州市','320000',2,'320500000000',4,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(956,'320501','市辖区','320500',3,'320501000000',0,0,0,1,'2024-01-23 14:23:34',NULL,NULL,NULL),(957,'320505','虎丘区','320500',3,'320505000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(958,'320506','吴中区','320500',3,'320506000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(959,'320507','相城区','320500',3,'320507000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(960,'320508','姑苏区','320500',3,'320508000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(961,'320509','吴江区','320500',3,'320509000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(962,'320576','苏州工业园区','320500',3,'320576000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(963,'320581','常熟市','320500',3,'320581000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(964,'320582','张家港市','320500',3,'320582000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(965,'320583','昆山市','320500',3,'320583000000',9,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(966,'320585','太仓市','320500',3,'320585000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(967,'320600','南通市','320000',2,'320600000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(968,'320601','市辖区','320600',3,'320601000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(969,'320612','通州区','320600',3,'320612000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(970,'320613','崇川区','320600',3,'320613000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(971,'320614','海门区','320600',3,'320614000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(972,'320623','如东县','320600',3,'320623000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(973,'320671','南通经济技术开发区','320600',3,'320671000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(974,'320681','启东市','320600',3,'320681000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(975,'320682','如皋市','320600',3,'320682000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(976,'320685','海安市','320600',3,'320685000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(977,'320700','连云港市','320000',2,'320700000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(978,'320701','市辖区','320700',3,'320701000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(979,'320703','连云区','320700',3,'320703000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(980,'320706','海州区','320700',3,'320706000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(981,'320707','赣榆区','320700',3,'320707000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(982,'320722','东海县','320700',3,'320722000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(983,'320723','灌云县','320700',3,'320723000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(984,'320724','灌南县','320700',3,'320724000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(985,'320771','连云港经济技术开发区','320700',3,'320771000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(986,'320800','淮安市','320000',2,'320800000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(987,'320801','市辖区','320800',3,'320801000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(988,'320803','淮安区','320800',3,'320803000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(989,'320804','淮阴区','320800',3,'320804000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(990,'320812','清江浦区','320800',3,'320812000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(991,'320813','洪泽区','320800',3,'320813000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(992,'320826','涟水县','320800',3,'320826000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(993,'320830','盱眙县','320800',3,'320830000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(994,'320831','金湖县','320800',3,'320831000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(995,'320871','淮安经济技术开发区','320800',3,'320871000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(996,'320900','盐城市','320000',2,'320900000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(997,'320901','市辖区','320900',3,'320901000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(998,'320902','亭湖区','320900',3,'320902000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(999,'320903','盐都区','320900',3,'320903000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1000,'320904','大丰区','320900',3,'320904000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1001,'320921','响水县','320900',3,'320921000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1002,'320922','滨海县','320900',3,'320922000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1003,'320923','阜宁县','320900',3,'320923000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1004,'320924','射阳县','320900',3,'320924000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1005,'320925','建湖县','320900',3,'320925000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1006,'320971','盐城经济技术开发区','320900',3,'320971000000',9,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1007,'320981','东台市','320900',3,'320981000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1008,'321000','扬州市','320000',2,'321000000000',9,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1009,'321001','市辖区','321000',3,'321001000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1010,'321002','广陵区','321000',3,'321002000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1011,'321003','邗江区','321000',3,'321003000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1012,'321012','江都区','321000',3,'321012000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1013,'321023','宝应县','321000',3,'321023000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1014,'321071','扬州经济技术开发区','321000',3,'321071000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1015,'321081','仪征市','321000',3,'321081000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1016,'321084','高邮市','321000',3,'321084000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1017,'321100','镇江市','320000',2,'321100000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1018,'321101','市辖区','321100',3,'321101000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1019,'321102','京口区','321100',3,'321102000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1020,'321111','润州区','321100',3,'321111000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1021,'321112','丹徒区','321100',3,'321112000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1022,'321171','镇江新区','321100',3,'321171000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1023,'321181','丹阳市','321100',3,'321181000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1024,'321182','扬中市','321100',3,'321182000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1025,'321183','句容市','321100',3,'321183000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1026,'321200','泰州市','320000',2,'321200000000',11,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1027,'321201','市辖区','321200',3,'321201000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1028,'321202','海陵区','321200',3,'321202000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1029,'321203','高港区','321200',3,'321203000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1030,'321204','姜堰区','321200',3,'321204000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1031,'321281','兴化市','321200',3,'321281000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1032,'321282','靖江市','321200',3,'321282000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1033,'321283','泰兴市','321200',3,'321283000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1034,'321300','宿迁市','320000',2,'321300000000',12,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1035,'321301','市辖区','321300',3,'321301000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1036,'321302','宿城区','321300',3,'321302000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1037,'321311','宿豫区','321300',3,'321311000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1038,'321322','沭阳县','321300',3,'321322000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1039,'321323','泗阳县','321300',3,'321323000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1040,'321324','泗洪县','321300',3,'321324000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1041,'321371','宿迁经济技术开发区','321300',3,'321371000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1042,'330000','浙江省','0',1,'330000000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1043,'330100','杭州市','330000',2,'330100000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1044,'330101','市辖区','330100',3,'330101000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1045,'330102','上城区','330100',3,'330102000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1046,'330105','拱墅区','330100',3,'330105000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1047,'330106','西湖区','330100',3,'330106000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1048,'330108','滨江区','330100',3,'330108000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1049,'330109','萧山区','330100',3,'330109000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1050,'330110','余杭区','330100',3,'330110000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1051,'330111','富阳区','330100',3,'330111000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1052,'330112','临安区','330100',3,'330112000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1053,'330113','临平区','330100',3,'330113000000',9,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1054,'330114','钱塘区','330100',3,'330114000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1055,'330122','桐庐县','330100',3,'330122000000',11,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1056,'330127','淳安县','330100',3,'330127000000',12,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1057,'330182','建德市','330100',3,'330182000000',13,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1058,'330200','宁波市','330000',2,'330200000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1059,'330201','市辖区','330200',3,'330201000000',0,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1060,'330203','海曙区','330200',3,'330203000000',1,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1061,'330205','江北区','330200',3,'330205000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1062,'330206','北仑区','330200',3,'330206000000',3,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1063,'330211','镇海区','330200',3,'330211000000',4,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1064,'330212','鄞州区','330200',3,'330212000000',5,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1065,'330213','奉化区','330200',3,'330213000000',6,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1066,'330225','象山县','330200',3,'330225000000',7,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1067,'330226','宁海县','330200',3,'330226000000',8,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1068,'330281','余姚市','330200',3,'330281000000',9,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1069,'330282','慈溪市','330200',3,'330282000000',10,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1070,'330300','温州市','330000',2,'330300000000',2,0,0,1,'2024-01-23 14:23:35',NULL,NULL,NULL),(1071,'330301','市辖区','330300',3,'330301000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1072,'330302','鹿城区','330300',3,'330302000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1073,'330303','龙湾区','330300',3,'330303000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1074,'330304','瓯海区','330300',3,'330304000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1075,'330305','洞头区','330300',3,'330305000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1076,'330324','永嘉县','330300',3,'330324000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1077,'330326','平阳县','330300',3,'330326000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1078,'330327','苍南县','330300',3,'330327000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1079,'330328','文成县','330300',3,'330328000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1080,'330329','泰顺县','330300',3,'330329000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1081,'330381','瑞安市','330300',3,'330381000000',10,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1082,'330382','乐清市','330300',3,'330382000000',11,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1083,'330383','龙港市','330300',3,'330383000000',12,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1084,'330400','嘉兴市','330000',2,'330400000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1085,'330401','市辖区','330400',3,'330401000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1086,'330402','南湖区','330400',3,'330402000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1087,'330411','秀洲区','330400',3,'330411000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1088,'330421','嘉善县','330400',3,'330421000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1089,'330424','海盐县','330400',3,'330424000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1090,'330481','海宁市','330400',3,'330481000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1091,'330482','平湖市','330400',3,'330482000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1092,'330483','桐乡市','330400',3,'330483000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1093,'330500','湖州市','330000',2,'330500000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1094,'330501','市辖区','330500',3,'330501000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1095,'330502','吴兴区','330500',3,'330502000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1096,'330503','南浔区','330500',3,'330503000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1097,'330521','德清县','330500',3,'330521000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1098,'330522','长兴县','330500',3,'330522000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1099,'330523','安吉县','330500',3,'330523000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1100,'330600','绍兴市','330000',2,'330600000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1101,'330601','市辖区','330600',3,'330601000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1102,'330602','越城区','330600',3,'330602000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1103,'330603','柯桥区','330600',3,'330603000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1104,'330604','上虞区','330600',3,'330604000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1105,'330624','新昌县','330600',3,'330624000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1106,'330681','诸暨市','330600',3,'330681000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1107,'330683','嵊州市','330600',3,'330683000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1108,'330700','金华市','330000',2,'330700000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1109,'330701','市辖区','330700',3,'330701000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1110,'330702','婺城区','330700',3,'330702000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1111,'330703','金东区','330700',3,'330703000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1112,'330723','武义县','330700',3,'330723000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1113,'330726','浦江县','330700',3,'330726000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1114,'330727','磐安县','330700',3,'330727000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1115,'330781','兰溪市','330700',3,'330781000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1116,'330782','义乌市','330700',3,'330782000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1117,'330783','东阳市','330700',3,'330783000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1118,'330784','永康市','330700',3,'330784000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1119,'330800','衢州市','330000',2,'330800000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1120,'330801','市辖区','330800',3,'330801000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1121,'330802','柯城区','330800',3,'330802000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1122,'330803','衢江区','330800',3,'330803000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1123,'330822','常山县','330800',3,'330822000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1124,'330824','开化县','330800',3,'330824000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1125,'330825','龙游县','330800',3,'330825000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1126,'330881','江山市','330800',3,'330881000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1127,'330900','舟山市','330000',2,'330900000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1128,'330901','市辖区','330900',3,'330901000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1129,'330902','定海区','330900',3,'330902000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1130,'330903','普陀区','330900',3,'330903000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1131,'330921','岱山县','330900',3,'330921000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1132,'330922','嵊泗县','330900',3,'330922000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1133,'331000','台州市','330000',2,'331000000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1134,'331001','市辖区','331000',3,'331001000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1135,'331002','椒江区','331000',3,'331002000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1136,'331003','黄岩区','331000',3,'331003000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1137,'331004','路桥区','331000',3,'331004000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1138,'331022','三门县','331000',3,'331022000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1139,'331023','天台县','331000',3,'331023000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1140,'331024','仙居县','331000',3,'331024000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1141,'331081','温岭市','331000',3,'331081000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1142,'331082','临海市','331000',3,'331082000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1143,'331083','玉环市','331000',3,'331083000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1144,'331100','丽水市','330000',2,'331100000000',10,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1145,'331101','市辖区','331100',3,'331101000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1146,'331102','莲都区','331100',3,'331102000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1147,'331121','青田县','331100',3,'331121000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1148,'331122','缙云县','331100',3,'331122000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1149,'331123','遂昌县','331100',3,'331123000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1150,'331124','松阳县','331100',3,'331124000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1151,'331125','云和县','331100',3,'331125000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1152,'331126','庆元县','331100',3,'331126000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1153,'331127','景宁畲族自治县','331100',3,'331127000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1154,'331181','龙泉市','331100',3,'331181000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1155,'340000','安徽省','0',1,'340000000000',11,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1156,'340100','合肥市','340000',2,'340100000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1157,'340101','市辖区','340100',3,'340101000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1158,'340102','瑶海区','340100',3,'340102000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1159,'340103','庐阳区','340100',3,'340103000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1160,'340104','蜀山区','340100',3,'340104000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1161,'340111','包河区','340100',3,'340111000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1162,'340121','长丰县','340100',3,'340121000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1163,'340122','肥东县','340100',3,'340122000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1164,'340123','肥西县','340100',3,'340123000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1165,'340124','庐江县','340100',3,'340124000000',8,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1166,'340176','合肥高新技术产业开发区','340100',3,'340176000000',9,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1167,'340177','合肥经济技术开发区','340100',3,'340177000000',10,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1168,'340178','合肥新站高新技术产业开发区','340100',3,'340178000000',11,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1169,'340181','巢湖市','340100',3,'340181000000',12,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1170,'340200','芜湖市','340000',2,'340200000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1171,'340201','市辖区','340200',3,'340201000000',0,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1172,'340202','镜湖区','340200',3,'340202000000',1,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1173,'340207','鸠江区','340200',3,'340207000000',2,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1174,'340209','弋江区','340200',3,'340209000000',3,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1175,'340210','湾沚区','340200',3,'340210000000',4,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1176,'340212','繁昌区','340200',3,'340212000000',5,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1177,'340223','南陵县','340200',3,'340223000000',6,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1178,'340271','芜湖经济技术开发区','340200',3,'340271000000',7,0,0,1,'2024-01-23 14:23:36',NULL,NULL,NULL),(1179,'340272','安徽芜湖三山经济开发区','340200',3,'340272000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1180,'340281','无为市','340200',3,'340281000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1181,'340300','蚌埠市','340000',2,'340300000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1182,'340301','市辖区','340300',3,'340301000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1183,'340302','龙子湖区','340300',3,'340302000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1184,'340303','蚌山区','340300',3,'340303000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1185,'340304','禹会区','340300',3,'340304000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1186,'340311','淮上区','340300',3,'340311000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1187,'340321','怀远县','340300',3,'340321000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1188,'340322','五河县','340300',3,'340322000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1189,'340323','固镇县','340300',3,'340323000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1190,'340371','蚌埠市高新技术开发区','340300',3,'340371000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1191,'340372','蚌埠市经济开发区','340300',3,'340372000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1192,'340400','淮南市','340000',2,'340400000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1193,'340401','市辖区','340400',3,'340401000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1194,'340402','大通区','340400',3,'340402000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1195,'340403','田家庵区','340400',3,'340403000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1196,'340404','谢家集区','340400',3,'340404000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1197,'340405','八公山区','340400',3,'340405000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1198,'340406','潘集区','340400',3,'340406000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1199,'340421','凤台县','340400',3,'340421000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1200,'340422','寿县','340400',3,'340422000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1201,'340500','马鞍山市','340000',2,'340500000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1202,'340501','市辖区','340500',3,'340501000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1203,'340503','花山区','340500',3,'340503000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1204,'340504','雨山区','340500',3,'340504000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1205,'340506','博望区','340500',3,'340506000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1206,'340521','当涂县','340500',3,'340521000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1207,'340522','含山县','340500',3,'340522000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1208,'340523','和县','340500',3,'340523000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1209,'340600','淮北市','340000',2,'340600000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1210,'340601','市辖区','340600',3,'340601000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1211,'340602','杜集区','340600',3,'340602000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1212,'340603','相山区','340600',3,'340603000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1213,'340604','烈山区','340600',3,'340604000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1214,'340621','濉溪县','340600',3,'340621000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1215,'340700','铜陵市','340000',2,'340700000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1216,'340701','市辖区','340700',3,'340701000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1217,'340705','铜官区','340700',3,'340705000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1218,'340706','义安区','340700',3,'340706000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1219,'340711','郊区','340700',3,'340711000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1220,'340722','枞阳县','340700',3,'340722000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1221,'340800','安庆市','340000',2,'340800000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1222,'340801','市辖区','340800',3,'340801000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1223,'340802','迎江区','340800',3,'340802000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1224,'340803','大观区','340800',3,'340803000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1225,'340811','宜秀区','340800',3,'340811000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1226,'340822','怀宁县','340800',3,'340822000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1227,'340825','太湖县','340800',3,'340825000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1228,'340826','宿松县','340800',3,'340826000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1229,'340827','望江县','340800',3,'340827000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1230,'340828','岳西县','340800',3,'340828000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1231,'340871','安徽安庆经济开发区','340800',3,'340871000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1232,'340881','桐城市','340800',3,'340881000000',10,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1233,'340882','潜山市','340800',3,'340882000000',11,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1234,'341000','黄山市','340000',2,'341000000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1235,'341001','市辖区','341000',3,'341001000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1236,'341002','屯溪区','341000',3,'341002000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1237,'341003','黄山区','341000',3,'341003000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1238,'341004','徽州区','341000',3,'341004000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1239,'341021','歙县','341000',3,'341021000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1240,'341022','休宁县','341000',3,'341022000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1241,'341023','黟县','341000',3,'341023000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1242,'341024','祁门县','341000',3,'341024000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1243,'341100','滁州市','340000',2,'341100000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1244,'341101','市辖区','341100',3,'341101000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1245,'341102','琅琊区','341100',3,'341102000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1246,'341103','南谯区','341100',3,'341103000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1247,'341122','来安县','341100',3,'341122000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1248,'341124','全椒县','341100',3,'341124000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1249,'341125','定远县','341100',3,'341125000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1250,'341126','凤阳县','341100',3,'341126000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1251,'341171','中新苏滁高新技术产业开发区','341100',3,'341171000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1252,'341172','滁州经济技术开发区','341100',3,'341172000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1253,'341181','天长市','341100',3,'341181000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1254,'341182','明光市','341100',3,'341182000000',10,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1255,'341200','阜阳市','340000',2,'341200000000',10,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1256,'341201','市辖区','341200',3,'341201000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1257,'341202','颍州区','341200',3,'341202000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1258,'341203','颍东区','341200',3,'341203000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1259,'341204','颍泉区','341200',3,'341204000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1260,'341221','临泉县','341200',3,'341221000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1261,'341222','太和县','341200',3,'341222000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1262,'341225','阜南县','341200',3,'341225000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1263,'341226','颍上县','341200',3,'341226000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1264,'341271','阜阳合肥现代产业园区','341200',3,'341271000000',8,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1265,'341272','阜阳经济技术开发区','341200',3,'341272000000',9,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1266,'341282','界首市','341200',3,'341282000000',10,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1267,'341300','宿州市','340000',2,'341300000000',11,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1268,'341301','市辖区','341300',3,'341301000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1269,'341302','埇桥区','341300',3,'341302000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1270,'341321','砀山县','341300',3,'341321000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1271,'341322','萧县','341300',3,'341322000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1272,'341323','灵璧县','341300',3,'341323000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1273,'341324','泗县','341300',3,'341324000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1274,'341371','宿州马鞍山现代产业园区','341300',3,'341371000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1275,'341372','宿州经济技术开发区','341300',3,'341372000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1276,'341500','六安市','340000',2,'341500000000',12,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1277,'341501','市辖区','341500',3,'341501000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1278,'341502','金安区','341500',3,'341502000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1279,'341503','裕安区','341500',3,'341503000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1280,'341504','叶集区','341500',3,'341504000000',3,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1281,'341522','霍邱县','341500',3,'341522000000',4,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1282,'341523','舒城县','341500',3,'341523000000',5,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1283,'341524','金寨县','341500',3,'341524000000',6,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1284,'341525','霍山县','341500',3,'341525000000',7,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1285,'341600','亳州市','340000',2,'341600000000',13,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1286,'341601','市辖区','341600',3,'341601000000',0,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1287,'341602','谯城区','341600',3,'341602000000',1,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1288,'341621','涡阳县','341600',3,'341621000000',2,0,0,1,'2024-01-23 14:23:37',NULL,NULL,NULL),(1289,'341622','蒙城县','341600',3,'341622000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1290,'341623','利辛县','341600',3,'341623000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1291,'341700','池州市','340000',2,'341700000000',14,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1292,'341701','市辖区','341700',3,'341701000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1293,'341702','贵池区','341700',3,'341702000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1294,'341721','东至县','341700',3,'341721000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1295,'341722','石台县','341700',3,'341722000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1296,'341723','青阳县','341700',3,'341723000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1297,'341800','宣城市','340000',2,'341800000000',15,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1298,'341801','市辖区','341800',3,'341801000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1299,'341802','宣州区','341800',3,'341802000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1300,'341821','郎溪县','341800',3,'341821000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1301,'341823','泾县','341800',3,'341823000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1302,'341824','绩溪县','341800',3,'341824000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1303,'341825','旌德县','341800',3,'341825000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1304,'341871','宣城市经济开发区','341800',3,'341871000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1305,'341881','宁国市','341800',3,'341881000000',7,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1306,'341882','广德市','341800',3,'341882000000',8,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1307,'350000','福建省','0',1,'350000000000',12,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1308,'350100','福州市','350000',2,'350100000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1309,'350101','市辖区','350100',3,'350101000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1310,'350102','鼓楼区','350100',3,'350102000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1311,'350103','台江区','350100',3,'350103000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1312,'350104','仓山区','350100',3,'350104000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1313,'350105','马尾区','350100',3,'350105000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1314,'350111','晋安区','350100',3,'350111000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1315,'350112','长乐区','350100',3,'350112000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1316,'350121','闽侯县','350100',3,'350121000000',7,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1317,'350122','连江县','350100',3,'350122000000',8,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1318,'350123','罗源县','350100',3,'350123000000',9,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1319,'350124','闽清县','350100',3,'350124000000',10,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1320,'350125','永泰县','350100',3,'350125000000',11,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1321,'350128','平潭县','350100',3,'350128000000',12,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1322,'350181','福清市','350100',3,'350181000000',13,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1323,'350200','厦门市','350000',2,'350200000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1324,'350201','市辖区','350200',3,'350201000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1325,'350203','思明区','350200',3,'350203000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1326,'350205','海沧区','350200',3,'350205000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1327,'350206','湖里区','350200',3,'350206000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1328,'350211','集美区','350200',3,'350211000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1329,'350212','同安区','350200',3,'350212000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1330,'350213','翔安区','350200',3,'350213000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1331,'350300','莆田市','350000',2,'350300000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1332,'350301','市辖区','350300',3,'350301000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1333,'350302','城厢区','350300',3,'350302000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1334,'350303','涵江区','350300',3,'350303000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1335,'350304','荔城区','350300',3,'350304000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1336,'350305','秀屿区','350300',3,'350305000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1337,'350322','仙游县','350300',3,'350322000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1338,'350400','三明市','350000',2,'350400000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1339,'350401','市辖区','350400',3,'350401000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1340,'350404','三元区','350400',3,'350404000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1341,'350405','沙县区','350400',3,'350405000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1342,'350421','明溪县','350400',3,'350421000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1343,'350423','清流县','350400',3,'350423000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1344,'350424','宁化县','350400',3,'350424000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1345,'350425','大田县','350400',3,'350425000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1346,'350426','尤溪县','350400',3,'350426000000',7,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1347,'350428','将乐县','350400',3,'350428000000',8,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1348,'350429','泰宁县','350400',3,'350429000000',9,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1349,'350430','建宁县','350400',3,'350430000000',10,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1350,'350481','永安市','350400',3,'350481000000',11,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1351,'350500','泉州市','350000',2,'350500000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1352,'350501','市辖区','350500',3,'350501000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1353,'350502','鲤城区','350500',3,'350502000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1354,'350503','丰泽区','350500',3,'350503000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1355,'350504','洛江区','350500',3,'350504000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1356,'350505','泉港区','350500',3,'350505000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1357,'350521','惠安县','350500',3,'350521000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1358,'350524','安溪县','350500',3,'350524000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1359,'350525','永春县','350500',3,'350525000000',7,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1360,'350526','德化县','350500',3,'350526000000',8,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1361,'350527','金门县','350500',3,'350527000000',9,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1362,'350581','石狮市','350500',3,'350581000000',10,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1363,'350582','晋江市','350500',3,'350582000000',11,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1364,'350583','南安市','350500',3,'350583000000',12,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1365,'350600','漳州市','350000',2,'350600000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1366,'350601','市辖区','350600',3,'350601000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1367,'350602','芗城区','350600',3,'350602000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1368,'350603','龙文区','350600',3,'350603000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1369,'350604','龙海区','350600',3,'350604000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1370,'350605','长泰区','350600',3,'350605000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1371,'350622','云霄县','350600',3,'350622000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1372,'350623','漳浦县','350600',3,'350623000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1373,'350624','诏安县','350600',3,'350624000000',7,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1374,'350626','东山县','350600',3,'350626000000',8,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1375,'350627','南靖县','350600',3,'350627000000',9,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1376,'350628','平和县','350600',3,'350628000000',10,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1377,'350629','华安县','350600',3,'350629000000',11,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1378,'350700','南平市','350000',2,'350700000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1379,'350701','市辖区','350700',3,'350701000000',0,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1380,'350702','延平区','350700',3,'350702000000',1,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1381,'350703','建阳区','350700',3,'350703000000',2,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1382,'350721','顺昌县','350700',3,'350721000000',3,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1383,'350722','浦城县','350700',3,'350722000000',4,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1384,'350723','光泽县','350700',3,'350723000000',5,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1385,'350724','松溪县','350700',3,'350724000000',6,0,0,1,'2024-01-23 14:23:38',NULL,NULL,NULL),(1386,'350725','政和县','350700',3,'350725000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1387,'350781','邵武市','350700',3,'350781000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1388,'350782','武夷山市','350700',3,'350782000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1389,'350783','建瓯市','350700',3,'350783000000',10,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1390,'350800','龙岩市','350000',2,'350800000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1391,'350801','市辖区','350800',3,'350801000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1392,'350802','新罗区','350800',3,'350802000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1393,'350803','永定区','350800',3,'350803000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1394,'350821','长汀县','350800',3,'350821000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1395,'350823','上杭县','350800',3,'350823000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1396,'350824','武平县','350800',3,'350824000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1397,'350825','连城县','350800',3,'350825000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1398,'350881','漳平市','350800',3,'350881000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1399,'350900','宁德市','350000',2,'350900000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1400,'350901','市辖区','350900',3,'350901000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1401,'350902','蕉城区','350900',3,'350902000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1402,'350921','霞浦县','350900',3,'350921000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1403,'350922','古田县','350900',3,'350922000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1404,'350923','屏南县','350900',3,'350923000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1405,'350924','寿宁县','350900',3,'350924000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1406,'350925','周宁县','350900',3,'350925000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1407,'350926','柘荣县','350900',3,'350926000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1408,'350981','福安市','350900',3,'350981000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1409,'350982','福鼎市','350900',3,'350982000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1410,'360000','江西省','0',1,'360000000000',13,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1411,'360100','南昌市','360000',2,'360100000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1412,'360101','市辖区','360100',3,'360101000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1413,'360102','东湖区','360100',3,'360102000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1414,'360103','西湖区','360100',3,'360103000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1415,'360104','青云谱区','360100',3,'360104000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1416,'360111','青山湖区','360100',3,'360111000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1417,'360112','新建区','360100',3,'360112000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1418,'360113','红谷滩区','360100',3,'360113000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1419,'360121','南昌县','360100',3,'360121000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1420,'360123','安义县','360100',3,'360123000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1421,'360124','进贤县','360100',3,'360124000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1422,'360200','景德镇市','360000',2,'360200000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1423,'360201','市辖区','360200',3,'360201000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1424,'360202','昌江区','360200',3,'360202000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1425,'360203','珠山区','360200',3,'360203000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1426,'360222','浮梁县','360200',3,'360222000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1427,'360281','乐平市','360200',3,'360281000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1428,'360300','萍乡市','360000',2,'360300000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1429,'360301','市辖区','360300',3,'360301000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1430,'360302','安源区','360300',3,'360302000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1431,'360313','湘东区','360300',3,'360313000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1432,'360321','莲花县','360300',3,'360321000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1433,'360322','上栗县','360300',3,'360322000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1434,'360323','芦溪县','360300',3,'360323000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1435,'360400','九江市','360000',2,'360400000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1436,'360401','市辖区','360400',3,'360401000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1437,'360402','濂溪区','360400',3,'360402000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1438,'360403','浔阳区','360400',3,'360403000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1439,'360404','柴桑区','360400',3,'360404000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1440,'360423','武宁县','360400',3,'360423000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1441,'360424','修水县','360400',3,'360424000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1442,'360425','永修县','360400',3,'360425000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1443,'360426','德安县','360400',3,'360426000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1444,'360428','都昌县','360400',3,'360428000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1445,'360429','湖口县','360400',3,'360429000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1446,'360430','彭泽县','360400',3,'360430000000',10,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1447,'360481','瑞昌市','360400',3,'360481000000',11,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1448,'360482','共青城市','360400',3,'360482000000',12,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1449,'360483','庐山市','360400',3,'360483000000',13,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1450,'360500','新余市','360000',2,'360500000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1451,'360501','市辖区','360500',3,'360501000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1452,'360502','渝水区','360500',3,'360502000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1453,'360521','分宜县','360500',3,'360521000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1454,'360600','鹰潭市','360000',2,'360600000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1455,'360601','市辖区','360600',3,'360601000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1456,'360602','月湖区','360600',3,'360602000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1457,'360603','余江区','360600',3,'360603000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1458,'360681','贵溪市','360600',3,'360681000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1459,'360700','赣州市','360000',2,'360700000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1460,'360701','市辖区','360700',3,'360701000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1461,'360702','章贡区','360700',3,'360702000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1462,'360703','南康区','360700',3,'360703000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1463,'360704','赣县区','360700',3,'360704000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1464,'360722','信丰县','360700',3,'360722000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1465,'360723','大余县','360700',3,'360723000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1466,'360724','上犹县','360700',3,'360724000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1467,'360725','崇义县','360700',3,'360725000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1468,'360726','安远县','360700',3,'360726000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1469,'360728','定南县','360700',3,'360728000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1470,'360729','全南县','360700',3,'360729000000',10,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1471,'360730','宁都县','360700',3,'360730000000',11,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1472,'360731','于都县','360700',3,'360731000000',12,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1473,'360732','兴国县','360700',3,'360732000000',13,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1474,'360733','会昌县','360700',3,'360733000000',14,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1475,'360734','寻乌县','360700',3,'360734000000',15,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1476,'360735','石城县','360700',3,'360735000000',16,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1477,'360781','瑞金市','360700',3,'360781000000',17,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1478,'360783','龙南市','360700',3,'360783000000',18,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1479,'360800','吉安市','360000',2,'360800000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1480,'360801','市辖区','360800',3,'360801000000',0,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1481,'360802','吉州区','360800',3,'360802000000',1,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1482,'360803','青原区','360800',3,'360803000000',2,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1483,'360821','吉安县','360800',3,'360821000000',3,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1484,'360822','吉水县','360800',3,'360822000000',4,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1485,'360823','峡江县','360800',3,'360823000000',5,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1486,'360824','新干县','360800',3,'360824000000',6,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1487,'360825','永丰县','360800',3,'360825000000',7,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1488,'360826','泰和县','360800',3,'360826000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1489,'360827','遂川县','360800',3,'360827000000',9,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1490,'360828','万安县','360800',3,'360828000000',10,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1491,'360829','安福县','360800',3,'360829000000',11,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1492,'360830','永新县','360800',3,'360830000000',12,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1493,'360881','井冈山市','360800',3,'360881000000',13,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1494,'360900','宜春市','360000',2,'360900000000',8,0,0,1,'2024-01-23 14:23:39',NULL,NULL,NULL),(1495,'360901','市辖区','360900',3,'360901000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1496,'360902','袁州区','360900',3,'360902000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1497,'360921','奉新县','360900',3,'360921000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1498,'360922','万载县','360900',3,'360922000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1499,'360923','上高县','360900',3,'360923000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1500,'360924','宜丰县','360900',3,'360924000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1501,'360925','靖安县','360900',3,'360925000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1502,'360926','铜鼓县','360900',3,'360926000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1503,'360981','丰城市','360900',3,'360981000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1504,'360982','樟树市','360900',3,'360982000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1505,'360983','高安市','360900',3,'360983000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1506,'361000','抚州市','360000',2,'361000000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1507,'361001','市辖区','361000',3,'361001000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1508,'361002','临川区','361000',3,'361002000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1509,'361003','东乡区','361000',3,'361003000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1510,'361021','南城县','361000',3,'361021000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1511,'361022','黎川县','361000',3,'361022000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1512,'361023','南丰县','361000',3,'361023000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1513,'361024','崇仁县','361000',3,'361024000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1514,'361025','乐安县','361000',3,'361025000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1515,'361026','宜黄县','361000',3,'361026000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1516,'361027','金溪县','361000',3,'361027000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1517,'361028','资溪县','361000',3,'361028000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1518,'361030','广昌县','361000',3,'361030000000',11,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1519,'361100','上饶市','360000',2,'361100000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1520,'361101','市辖区','361100',3,'361101000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1521,'361102','信州区','361100',3,'361102000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1522,'361103','广丰区','361100',3,'361103000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1523,'361104','广信区','361100',3,'361104000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1524,'361123','玉山县','361100',3,'361123000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1525,'361124','铅山县','361100',3,'361124000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1526,'361125','横峰县','361100',3,'361125000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1527,'361126','弋阳县','361100',3,'361126000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1528,'361127','余干县','361100',3,'361127000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1529,'361128','鄱阳县','361100',3,'361128000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1530,'361129','万年县','361100',3,'361129000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1531,'361130','婺源县','361100',3,'361130000000',11,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1532,'361181','德兴市','361100',3,'361181000000',12,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1533,'370000','山东省','0',1,'370000000000',14,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1534,'370100','济南市','370000',2,'370100000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1535,'370101','市辖区','370100',3,'370101000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1536,'370102','历下区','370100',3,'370102000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1537,'370103','市中区','370100',3,'370103000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1538,'370104','槐荫区','370100',3,'370104000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1539,'370105','天桥区','370100',3,'370105000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1540,'370112','历城区','370100',3,'370112000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1541,'370113','长清区','370100',3,'370113000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1542,'370114','章丘区','370100',3,'370114000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1543,'370115','济阳区','370100',3,'370115000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1544,'370116','莱芜区','370100',3,'370116000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1545,'370117','钢城区','370100',3,'370117000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1546,'370124','平阴县','370100',3,'370124000000',11,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1547,'370126','商河县','370100',3,'370126000000',12,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1548,'370176','济南高新技术产业开发区','370100',3,'370176000000',13,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1549,'370200','青岛市','370000',2,'370200000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1550,'370201','市辖区','370200',3,'370201000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1551,'370202','市南区','370200',3,'370202000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1552,'370203','市北区','370200',3,'370203000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1553,'370211','黄岛区','370200',3,'370211000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1554,'370212','崂山区','370200',3,'370212000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1555,'370213','李沧区','370200',3,'370213000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1556,'370214','城阳区','370200',3,'370214000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1557,'370215','即墨区','370200',3,'370215000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1558,'370281','胶州市','370200',3,'370281000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1559,'370283','平度市','370200',3,'370283000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1560,'370285','莱西市','370200',3,'370285000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1561,'370300','淄博市','370000',2,'370300000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1562,'370301','市辖区','370300',3,'370301000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1563,'370302','淄川区','370300',3,'370302000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1564,'370303','张店区','370300',3,'370303000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1565,'370304','博山区','370300',3,'370304000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1566,'370305','临淄区','370300',3,'370305000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1567,'370306','周村区','370300',3,'370306000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1568,'370321','桓台县','370300',3,'370321000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1569,'370322','高青县','370300',3,'370322000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1570,'370323','沂源县','370300',3,'370323000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1571,'370400','枣庄市','370000',2,'370400000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1572,'370401','市辖区','370400',3,'370401000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1573,'370402','市中区','370400',3,'370402000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1574,'370403','薛城区','370400',3,'370403000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1575,'370404','峄城区','370400',3,'370404000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1576,'370405','台儿庄区','370400',3,'370405000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1577,'370406','山亭区','370400',3,'370406000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1578,'370481','滕州市','370400',3,'370481000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1579,'370500','东营市','370000',2,'370500000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1580,'370501','市辖区','370500',3,'370501000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1581,'370502','东营区','370500',3,'370502000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1582,'370503','河口区','370500',3,'370503000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1583,'370505','垦利区','370500',3,'370505000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1584,'370522','利津县','370500',3,'370522000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1585,'370523','广饶县','370500',3,'370523000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1586,'370571','东营经济技术开发区','370500',3,'370571000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1587,'370572','东营港经济开发区','370500',3,'370572000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1588,'370600','烟台市','370000',2,'370600000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1589,'370601','市辖区','370600',3,'370601000000',0,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1590,'370602','芝罘区','370600',3,'370602000000',1,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1591,'370611','福山区','370600',3,'370611000000',2,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1592,'370612','牟平区','370600',3,'370612000000',3,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1593,'370613','莱山区','370600',3,'370613000000',4,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1594,'370614','蓬莱区','370600',3,'370614000000',5,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1595,'370671','烟台高新技术产业开发区','370600',3,'370671000000',6,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1596,'370676','烟台经济技术开发区','370600',3,'370676000000',7,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1597,'370681','龙口市','370600',3,'370681000000',8,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1598,'370682','莱阳市','370600',3,'370682000000',9,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1599,'370683','莱州市','370600',3,'370683000000',10,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1600,'370685','招远市','370600',3,'370685000000',11,0,0,1,'2024-01-23 14:23:40',NULL,NULL,NULL),(1601,'370686','栖霞市','370600',3,'370686000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1602,'370687','海阳市','370600',3,'370687000000',13,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1603,'370700','潍坊市','370000',2,'370700000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1604,'370701','市辖区','370700',3,'370701000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1605,'370702','潍城区','370700',3,'370702000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1606,'370703','寒亭区','370700',3,'370703000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1607,'370704','坊子区','370700',3,'370704000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1608,'370705','奎文区','370700',3,'370705000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1609,'370724','临朐县','370700',3,'370724000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1610,'370725','昌乐县','370700',3,'370725000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1611,'370772','潍坊滨海经济技术开发区','370700',3,'370772000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1612,'370781','青州市','370700',3,'370781000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1613,'370782','诸城市','370700',3,'370782000000',9,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1614,'370783','寿光市','370700',3,'370783000000',10,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1615,'370784','安丘市','370700',3,'370784000000',11,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1616,'370785','高密市','370700',3,'370785000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1617,'370786','昌邑市','370700',3,'370786000000',13,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1618,'370800','济宁市','370000',2,'370800000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1619,'370801','市辖区','370800',3,'370801000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1620,'370811','任城区','370800',3,'370811000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1621,'370812','兖州区','370800',3,'370812000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1622,'370826','微山县','370800',3,'370826000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1623,'370827','鱼台县','370800',3,'370827000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1624,'370828','金乡县','370800',3,'370828000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1625,'370829','嘉祥县','370800',3,'370829000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1626,'370830','汶上县','370800',3,'370830000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1627,'370831','泗水县','370800',3,'370831000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1628,'370832','梁山县','370800',3,'370832000000',9,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1629,'370871','济宁高新技术产业开发区','370800',3,'370871000000',10,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1630,'370881','曲阜市','370800',3,'370881000000',11,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1631,'370883','邹城市','370800',3,'370883000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1632,'370900','泰安市','370000',2,'370900000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1633,'370901','市辖区','370900',3,'370901000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1634,'370902','泰山区','370900',3,'370902000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1635,'370911','岱岳区','370900',3,'370911000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1636,'370921','宁阳县','370900',3,'370921000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1637,'370923','东平县','370900',3,'370923000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1638,'370982','新泰市','370900',3,'370982000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1639,'370983','肥城市','370900',3,'370983000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1640,'371000','威海市','370000',2,'371000000000',9,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1641,'371001','市辖区','371000',3,'371001000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1642,'371002','环翠区','371000',3,'371002000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1643,'371003','文登区','371000',3,'371003000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1644,'371071','威海火炬高技术产业开发区','371000',3,'371071000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1645,'371072','威海经济技术开发区','371000',3,'371072000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1646,'371073','威海临港经济技术开发区','371000',3,'371073000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1647,'371082','荣成市','371000',3,'371082000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1648,'371083','乳山市','371000',3,'371083000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1649,'371100','日照市','370000',2,'371100000000',10,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1650,'371101','市辖区','371100',3,'371101000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1651,'371102','东港区','371100',3,'371102000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1652,'371103','岚山区','371100',3,'371103000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1653,'371121','五莲县','371100',3,'371121000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1654,'371122','莒县','371100',3,'371122000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1655,'371171','日照经济技术开发区','371100',3,'371171000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1656,'371300','临沂市','370000',2,'371300000000',11,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1657,'371301','市辖区','371300',3,'371301000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1658,'371302','兰山区','371300',3,'371302000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1659,'371311','罗庄区','371300',3,'371311000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1660,'371312','河东区','371300',3,'371312000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1661,'371321','沂南县','371300',3,'371321000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1662,'371322','郯城县','371300',3,'371322000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1663,'371323','沂水县','371300',3,'371323000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1664,'371324','兰陵县','371300',3,'371324000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1665,'371325','费县','371300',3,'371325000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1666,'371326','平邑县','371300',3,'371326000000',9,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1667,'371327','莒南县','371300',3,'371327000000',10,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1668,'371328','蒙阴县','371300',3,'371328000000',11,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1669,'371329','临沭县','371300',3,'371329000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1670,'371371','临沂高新技术产业开发区','371300',3,'371371000000',13,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1671,'371400','德州市','370000',2,'371400000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1672,'371401','市辖区','371400',3,'371401000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1673,'371402','德城区','371400',3,'371402000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1674,'371403','陵城区','371400',3,'371403000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1675,'371422','宁津县','371400',3,'371422000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1676,'371423','庆云县','371400',3,'371423000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1677,'371424','临邑县','371400',3,'371424000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1678,'371425','齐河县','371400',3,'371425000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1679,'371426','平原县','371400',3,'371426000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1680,'371427','夏津县','371400',3,'371427000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1681,'371428','武城县','371400',3,'371428000000',9,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1682,'371471','德州天衢新区','371400',3,'371471000000',10,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1683,'371481','乐陵市','371400',3,'371481000000',11,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1684,'371482','禹城市','371400',3,'371482000000',12,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1685,'371500','聊城市','370000',2,'371500000000',13,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1686,'371501','市辖区','371500',3,'371501000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1687,'371502','东昌府区','371500',3,'371502000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1688,'371503','茌平区','371500',3,'371503000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1689,'371521','阳谷县','371500',3,'371521000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1690,'371522','莘县','371500',3,'371522000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1691,'371524','东阿县','371500',3,'371524000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1692,'371525','冠县','371500',3,'371525000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1693,'371526','高唐县','371500',3,'371526000000',7,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1694,'371581','临清市','371500',3,'371581000000',8,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1695,'371600','滨州市','370000',2,'371600000000',14,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1696,'371601','市辖区','371600',3,'371601000000',0,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1697,'371602','滨城区','371600',3,'371602000000',1,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1698,'371603','沾化区','371600',3,'371603000000',2,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1699,'371621','惠民县','371600',3,'371621000000',3,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1700,'371622','阳信县','371600',3,'371622000000',4,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1701,'371623','无棣县','371600',3,'371623000000',5,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1702,'371625','博兴县','371600',3,'371625000000',6,0,0,1,'2024-01-23 14:23:41',NULL,NULL,NULL),(1703,'371681','邹平市','371600',3,'371681000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1704,'371700','菏泽市','370000',2,'371700000000',15,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1705,'371701','市辖区','371700',3,'371701000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1706,'371702','牡丹区','371700',3,'371702000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1707,'371703','定陶区','371700',3,'371703000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1708,'371721','曹县','371700',3,'371721000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1709,'371722','单县','371700',3,'371722000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1710,'371723','成武县','371700',3,'371723000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1711,'371724','巨野县','371700',3,'371724000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1712,'371725','郓城县','371700',3,'371725000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1713,'371726','鄄城县','371700',3,'371726000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1714,'371728','东明县','371700',3,'371728000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1715,'371771','菏泽经济技术开发区','371700',3,'371771000000',10,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1716,'371772','菏泽高新技术开发区','371700',3,'371772000000',11,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1717,'410000','河南省','0',1,'410000000000',15,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1718,'410100','郑州市','410000',2,'410100000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1719,'410101','市辖区','410100',3,'410101000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1720,'410102','中原区','410100',3,'410102000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1721,'410103','二七区','410100',3,'410103000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1722,'410104','管城回族区','410100',3,'410104000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1723,'410105','金水区','410100',3,'410105000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1724,'410106','上街区','410100',3,'410106000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1725,'410108','惠济区','410100',3,'410108000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1726,'410122','中牟县','410100',3,'410122000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1727,'410171','郑州经济技术开发区','410100',3,'410171000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1728,'410172','郑州高新技术产业开发区','410100',3,'410172000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1729,'410173','郑州航空港经济综合实验区','410100',3,'410173000000',10,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1730,'410181','巩义市','410100',3,'410181000000',11,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1731,'410182','荥阳市','410100',3,'410182000000',12,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1732,'410183','新密市','410100',3,'410183000000',13,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1733,'410184','新郑市','410100',3,'410184000000',14,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1734,'410185','登封市','410100',3,'410185000000',15,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1735,'410200','开封市','410000',2,'410200000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1736,'410201','市辖区','410200',3,'410201000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1737,'410202','龙亭区','410200',3,'410202000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1738,'410203','顺河回族区','410200',3,'410203000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1739,'410204','鼓楼区','410200',3,'410204000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1740,'410205','禹王台区','410200',3,'410205000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1741,'410212','祥符区','410200',3,'410212000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1742,'410221','杞县','410200',3,'410221000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1743,'410222','通许县','410200',3,'410222000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1744,'410223','尉氏县','410200',3,'410223000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1745,'410225','兰考县','410200',3,'410225000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1746,'410300','洛阳市','410000',2,'410300000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1747,'410301','市辖区','410300',3,'410301000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1748,'410302','老城区','410300',3,'410302000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1749,'410303','西工区','410300',3,'410303000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1750,'410304','瀍河回族区','410300',3,'410304000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1751,'410305','涧西区','410300',3,'410305000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1752,'410307','偃师区','410300',3,'410307000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1753,'410308','孟津区','410300',3,'410308000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1754,'410311','洛龙区','410300',3,'410311000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1755,'410323','新安县','410300',3,'410323000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1756,'410324','栾川县','410300',3,'410324000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1757,'410325','嵩县','410300',3,'410325000000',10,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1758,'410326','汝阳县','410300',3,'410326000000',11,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1759,'410327','宜阳县','410300',3,'410327000000',12,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1760,'410328','洛宁县','410300',3,'410328000000',13,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1761,'410329','伊川县','410300',3,'410329000000',14,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1762,'410371','洛阳高新技术产业开发区','410300',3,'410371000000',15,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1763,'410400','平顶山市','410000',2,'410400000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1764,'410401','市辖区','410400',3,'410401000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1765,'410402','新华区','410400',3,'410402000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1766,'410403','卫东区','410400',3,'410403000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1767,'410404','石龙区','410400',3,'410404000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1768,'410411','湛河区','410400',3,'410411000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1769,'410421','宝丰县','410400',3,'410421000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1770,'410422','叶县','410400',3,'410422000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1771,'410423','鲁山县','410400',3,'410423000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1772,'410425','郏县','410400',3,'410425000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1773,'410471','平顶山高新技术产业开发区','410400',3,'410471000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1774,'410472','平顶山市城乡一体化示范区','410400',3,'410472000000',10,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1775,'410481','舞钢市','410400',3,'410481000000',11,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1776,'410482','汝州市','410400',3,'410482000000',12,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1777,'410500','安阳市','410000',2,'410500000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1778,'410501','市辖区','410500',3,'410501000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1779,'410502','文峰区','410500',3,'410502000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1780,'410503','北关区','410500',3,'410503000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1781,'410505','殷都区','410500',3,'410505000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1782,'410506','龙安区','410500',3,'410506000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1783,'410522','安阳县','410500',3,'410522000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1784,'410523','汤阴县','410500',3,'410523000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1785,'410526','滑县','410500',3,'410526000000',7,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1786,'410527','内黄县','410500',3,'410527000000',8,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1787,'410571','安阳高新技术产业开发区','410500',3,'410571000000',9,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1788,'410581','林州市','410500',3,'410581000000',10,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1789,'410600','鹤壁市','410000',2,'410600000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1790,'410601','市辖区','410600',3,'410601000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1791,'410602','鹤山区','410600',3,'410602000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1792,'410603','山城区','410600',3,'410603000000',2,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1793,'410611','淇滨区','410600',3,'410611000000',3,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1794,'410621','浚县','410600',3,'410621000000',4,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1795,'410622','淇县','410600',3,'410622000000',5,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1796,'410671','鹤壁经济技术开发区','410600',3,'410671000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1797,'410700','新乡市','410000',2,'410700000000',6,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1798,'410701','市辖区','410700',3,'410701000000',0,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1799,'410702','红旗区','410700',3,'410702000000',1,0,0,1,'2024-01-23 14:23:42',NULL,NULL,NULL),(1800,'410703','卫滨区','410700',3,'410703000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1801,'410704','凤泉区','410700',3,'410704000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1802,'410711','牧野区','410700',3,'410711000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1803,'410721','新乡县','410700',3,'410721000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1804,'410724','获嘉县','410700',3,'410724000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1805,'410725','原阳县','410700',3,'410725000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1806,'410726','延津县','410700',3,'410726000000',8,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1807,'410727','封丘县','410700',3,'410727000000',9,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1808,'410771','新乡高新技术产业开发区','410700',3,'410771000000',10,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1809,'410772','新乡经济技术开发区','410700',3,'410772000000',11,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1810,'410773','新乡市平原城乡一体化示范区','410700',3,'410773000000',12,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1811,'410781','卫辉市','410700',3,'410781000000',13,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1812,'410782','辉县市','410700',3,'410782000000',14,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1813,'410783','长垣市','410700',3,'410783000000',15,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1814,'410800','焦作市','410000',2,'410800000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1815,'410801','市辖区','410800',3,'410801000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1816,'410802','解放区','410800',3,'410802000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1817,'410803','中站区','410800',3,'410803000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1818,'410804','马村区','410800',3,'410804000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1819,'410811','山阳区','410800',3,'410811000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1820,'410821','修武县','410800',3,'410821000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1821,'410822','博爱县','410800',3,'410822000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1822,'410823','武陟县','410800',3,'410823000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1823,'410825','温县','410800',3,'410825000000',8,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1824,'410871','焦作城乡一体化示范区','410800',3,'410871000000',9,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1825,'410882','沁阳市','410800',3,'410882000000',10,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1826,'410883','孟州市','410800',3,'410883000000',11,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1827,'410900','濮阳市','410000',2,'410900000000',8,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1828,'410901','市辖区','410900',3,'410901000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1829,'410902','华龙区','410900',3,'410902000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1830,'410922','清丰县','410900',3,'410922000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1831,'410923','南乐县','410900',3,'410923000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1832,'410926','范县','410900',3,'410926000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1833,'410927','台前县','410900',3,'410927000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1834,'410928','濮阳县','410900',3,'410928000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1835,'410971','河南濮阳工业园区','410900',3,'410971000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1836,'410972','濮阳经济技术开发区','410900',3,'410972000000',8,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1837,'411000','许昌市','410000',2,'411000000000',9,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1838,'411001','市辖区','411000',3,'411001000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1839,'411002','魏都区','411000',3,'411002000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1840,'411003','建安区','411000',3,'411003000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1841,'411024','鄢陵县','411000',3,'411024000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1842,'411025','襄城县','411000',3,'411025000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1843,'411071','许昌经济技术开发区','411000',3,'411071000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1844,'411081','禹州市','411000',3,'411081000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1845,'411082','长葛市','411000',3,'411082000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1846,'411100','漯河市','410000',2,'411100000000',10,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1847,'411101','市辖区','411100',3,'411101000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1848,'411102','源汇区','411100',3,'411102000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1849,'411103','郾城区','411100',3,'411103000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1850,'411104','召陵区','411100',3,'411104000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1851,'411121','舞阳县','411100',3,'411121000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1852,'411122','临颍县','411100',3,'411122000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1853,'411171','漯河经济技术开发区','411100',3,'411171000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1854,'411200','三门峡市','410000',2,'411200000000',11,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1855,'411201','市辖区','411200',3,'411201000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1856,'411202','湖滨区','411200',3,'411202000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1857,'411203','陕州区','411200',3,'411203000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1858,'411221','渑池县','411200',3,'411221000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1859,'411224','卢氏县','411200',3,'411224000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1860,'411271','河南三门峡经济开发区','411200',3,'411271000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1861,'411281','义马市','411200',3,'411281000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1862,'411282','灵宝市','411200',3,'411282000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1863,'411300','南阳市','410000',2,'411300000000',12,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1864,'411301','市辖区','411300',3,'411301000000',0,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1865,'411302','宛城区','411300',3,'411302000000',1,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1866,'411303','卧龙区','411300',3,'411303000000',2,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1867,'411321','南召县','411300',3,'411321000000',3,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1868,'411322','方城县','411300',3,'411322000000',4,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1869,'411323','西峡县','411300',3,'411323000000',5,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1870,'411324','镇平县','411300',3,'411324000000',6,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1871,'411325','内乡县','411300',3,'411325000000',7,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1872,'411326','淅川县','411300',3,'411326000000',8,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1873,'411327','社旗县','411300',3,'411327000000',9,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1874,'411328','唐河县','411300',3,'411328000000',10,0,0,1,'2024-01-23 14:23:43',NULL,NULL,NULL),(1875,'411329','新野县','411300',3,'411329000000',11,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1876,'411330','桐柏县','411300',3,'411330000000',12,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1877,'411371','南阳高新技术产业开发区','411300',3,'411371000000',13,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1878,'411372','南阳市城乡一体化示范区','411300',3,'411372000000',14,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1879,'411381','邓州市','411300',3,'411381000000',15,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1880,'411400','商丘市','410000',2,'411400000000',13,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1881,'411401','市辖区','411400',3,'411401000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1882,'411402','梁园区','411400',3,'411402000000',1,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1883,'411403','睢阳区','411400',3,'411403000000',2,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1884,'411421','民权县','411400',3,'411421000000',3,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1885,'411422','睢县','411400',3,'411422000000',4,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1886,'411423','宁陵县','411400',3,'411423000000',5,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1887,'411424','柘城县','411400',3,'411424000000',6,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1888,'411425','虞城县','411400',3,'411425000000',7,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1889,'411426','夏邑县','411400',3,'411426000000',8,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1890,'411471','豫东综合物流产业聚集区','411400',3,'411471000000',9,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1891,'411472','河南商丘经济开发区','411400',3,'411472000000',10,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1892,'411481','永城市','411400',3,'411481000000',11,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1893,'411500','信阳市','410000',2,'411500000000',14,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1894,'411501','市辖区','411500',3,'411501000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1895,'411502','浉河区','411500',3,'411502000000',1,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1896,'411503','平桥区','411500',3,'411503000000',2,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1897,'411521','罗山县','411500',3,'411521000000',3,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1898,'411522','光山县','411500',3,'411522000000',4,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1899,'411523','新县','411500',3,'411523000000',5,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1900,'411524','商城县','411500',3,'411524000000',6,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1901,'411525','固始县','411500',3,'411525000000',7,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1902,'411526','潢川县','411500',3,'411526000000',8,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1903,'411527','淮滨县','411500',3,'411527000000',9,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1904,'411528','息县','411500',3,'411528000000',10,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1905,'411571','信阳高新技术产业开发区','411500',3,'411571000000',11,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1906,'411600','周口市','410000',2,'411600000000',15,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1907,'411601','市辖区','411600',3,'411601000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1908,'411602','川汇区','411600',3,'411602000000',1,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1909,'411603','淮阳区','411600',3,'411603000000',2,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1910,'411621','扶沟县','411600',3,'411621000000',3,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1911,'411622','西华县','411600',3,'411622000000',4,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1912,'411623','商水县','411600',3,'411623000000',5,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1913,'411624','沈丘县','411600',3,'411624000000',6,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1914,'411625','郸城县','411600',3,'411625000000',7,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1915,'411627','太康县','411600',3,'411627000000',8,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1916,'411628','鹿邑县','411600',3,'411628000000',9,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1917,'411671','周口临港开发区','411600',3,'411671000000',10,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1918,'411681','项城市','411600',3,'411681000000',11,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1919,'411700','驻马店市','410000',2,'411700000000',16,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1920,'411701','市辖区','411700',3,'411701000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1921,'411702','驿城区','411700',3,'411702000000',1,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1922,'411721','西平县','411700',3,'411721000000',2,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1923,'411722','上蔡县','411700',3,'411722000000',3,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1924,'411723','平舆县','411700',3,'411723000000',4,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1925,'411724','正阳县','411700',3,'411724000000',5,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1926,'411725','确山县','411700',3,'411725000000',6,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1927,'411726','泌阳县','411700',3,'411726000000',7,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1928,'411727','汝南县','411700',3,'411727000000',8,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1929,'411728','遂平县','411700',3,'411728000000',9,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1930,'411729','新蔡县','411700',3,'411729000000',10,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1931,'411771','河南驻马店经济开发区','411700',3,'411771000000',11,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1932,'419000','省直辖县级行政区划','410000',2,'419000000000',17,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1933,'419001','济源市','419000',3,'419001000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1934,'420000','湖北省','0',1,'420000000000',16,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1935,'420100','武汉市','420000',2,'420100000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1936,'420101','市辖区','420100',3,'420101000000',0,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1937,'420102','江岸区','420100',3,'420102000000',1,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1938,'420103','江汉区','420100',3,'420103000000',2,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1939,'420104','硚口区','420100',3,'420104000000',3,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1940,'420105','汉阳区','420100',3,'420105000000',4,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1941,'420106','武昌区','420100',3,'420106000000',5,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1942,'420107','青山区','420100',3,'420107000000',6,0,0,1,'2024-01-23 14:23:44',NULL,NULL,NULL),(1943,'420111','洪山区','420100',3,'420111000000',7,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1944,'420112','东西湖区','420100',3,'420112000000',8,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1945,'420113','汉南区','420100',3,'420113000000',9,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1946,'420114','蔡甸区','420100',3,'420114000000',10,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1947,'420115','江夏区','420100',3,'420115000000',11,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1948,'420116','黄陂区','420100',3,'420116000000',12,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1949,'420117','新洲区','420100',3,'420117000000',13,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1950,'420200','黄石市','420000',2,'420200000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1951,'420201','市辖区','420200',3,'420201000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1952,'420202','黄石港区','420200',3,'420202000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1953,'420203','西塞山区','420200',3,'420203000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1954,'420204','下陆区','420200',3,'420204000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1955,'420205','铁山区','420200',3,'420205000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1956,'420222','阳新县','420200',3,'420222000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1957,'420281','大冶市','420200',3,'420281000000',6,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1958,'420300','十堰市','420000',2,'420300000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1959,'420301','市辖区','420300',3,'420301000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1960,'420302','茅箭区','420300',3,'420302000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1961,'420303','张湾区','420300',3,'420303000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1962,'420304','郧阳区','420300',3,'420304000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1963,'420322','郧西县','420300',3,'420322000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1964,'420323','竹山县','420300',3,'420323000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1965,'420324','竹溪县','420300',3,'420324000000',6,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1966,'420325','房县','420300',3,'420325000000',7,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1967,'420381','丹江口市','420300',3,'420381000000',8,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1968,'420500','宜昌市','420000',2,'420500000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1969,'420501','市辖区','420500',3,'420501000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1970,'420502','西陵区','420500',3,'420502000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1971,'420503','伍家岗区','420500',3,'420503000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1972,'420504','点军区','420500',3,'420504000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1973,'420505','猇亭区','420500',3,'420505000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1974,'420506','夷陵区','420500',3,'420506000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1975,'420525','远安县','420500',3,'420525000000',6,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1976,'420526','兴山县','420500',3,'420526000000',7,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1977,'420527','秭归县','420500',3,'420527000000',8,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1978,'420528','长阳土家族自治县','420500',3,'420528000000',9,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1979,'420529','五峰土家族自治县','420500',3,'420529000000',10,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1980,'420581','宜都市','420500',3,'420581000000',11,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1981,'420582','当阳市','420500',3,'420582000000',12,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1982,'420583','枝江市','420500',3,'420583000000',13,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1983,'420600','襄阳市','420000',2,'420600000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1984,'420601','市辖区','420600',3,'420601000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1985,'420602','襄城区','420600',3,'420602000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1986,'420606','樊城区','420600',3,'420606000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1987,'420607','襄州区','420600',3,'420607000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1988,'420624','南漳县','420600',3,'420624000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1989,'420625','谷城县','420600',3,'420625000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1990,'420626','保康县','420600',3,'420626000000',6,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1991,'420682','老河口市','420600',3,'420682000000',7,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1992,'420683','枣阳市','420600',3,'420683000000',8,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1993,'420684','宜城市','420600',3,'420684000000',9,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1994,'420700','鄂州市','420000',2,'420700000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1995,'420701','市辖区','420700',3,'420701000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1996,'420702','梁子湖区','420700',3,'420702000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1997,'420703','华容区','420700',3,'420703000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1998,'420704','鄂城区','420700',3,'420704000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(1999,'420800','荆门市','420000',2,'420800000000',6,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2000,'420801','市辖区','420800',3,'420801000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2001,'420802','东宝区','420800',3,'420802000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2002,'420804','掇刀区','420800',3,'420804000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2003,'420822','沙洋县','420800',3,'420822000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2004,'420881','钟祥市','420800',3,'420881000000',4,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2005,'420882','京山市','420800',3,'420882000000',5,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2006,'420900','孝感市','420000',2,'420900000000',7,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2007,'420901','市辖区','420900',3,'420901000000',0,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2008,'420902','孝南区','420900',3,'420902000000',1,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2009,'420921','孝昌县','420900',3,'420921000000',2,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2010,'420922','大悟县','420900',3,'420922000000',3,0,0,1,'2024-01-23 14:23:45',NULL,NULL,NULL),(2011,'420923','云梦县','420900',3,'420923000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2012,'420981','应城市','420900',3,'420981000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2013,'420982','安陆市','420900',3,'420982000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2014,'420984','汉川市','420900',3,'420984000000',7,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2015,'421000','荆州市','420000',2,'421000000000',8,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2016,'421001','市辖区','421000',3,'421001000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2017,'421002','沙市区','421000',3,'421002000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2018,'421003','荆州区','421000',3,'421003000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2019,'421022','公安县','421000',3,'421022000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2020,'421024','江陵县','421000',3,'421024000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2021,'421071','荆州经济技术开发区','421000',3,'421071000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2022,'421081','石首市','421000',3,'421081000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2023,'421083','洪湖市','421000',3,'421083000000',7,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2024,'421087','松滋市','421000',3,'421087000000',8,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2025,'421088','监利市','421000',3,'421088000000',9,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2026,'421100','黄冈市','420000',2,'421100000000',9,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2027,'421101','市辖区','421100',3,'421101000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2028,'421102','黄州区','421100',3,'421102000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2029,'421121','团风县','421100',3,'421121000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2030,'421122','红安县','421100',3,'421122000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2031,'421123','罗田县','421100',3,'421123000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2032,'421124','英山县','421100',3,'421124000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2033,'421125','浠水县','421100',3,'421125000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2034,'421126','蕲春县','421100',3,'421126000000',7,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2035,'421127','黄梅县','421100',3,'421127000000',8,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2036,'421171','龙感湖管理区','421100',3,'421171000000',9,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2037,'421181','麻城市','421100',3,'421181000000',10,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2038,'421182','武穴市','421100',3,'421182000000',11,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2039,'421200','咸宁市','420000',2,'421200000000',10,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2040,'421201','市辖区','421200',3,'421201000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2041,'421202','咸安区','421200',3,'421202000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2042,'421221','嘉鱼县','421200',3,'421221000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2043,'421222','通城县','421200',3,'421222000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2044,'421223','崇阳县','421200',3,'421223000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2045,'421224','通山县','421200',3,'421224000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2046,'421281','赤壁市','421200',3,'421281000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2047,'421300','随州市','420000',2,'421300000000',11,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2048,'421301','市辖区','421300',3,'421301000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2049,'421303','曾都区','421300',3,'421303000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2050,'421321','随县','421300',3,'421321000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2051,'421381','广水市','421300',3,'421381000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2052,'422800','恩施土家族苗族自治州','420000',2,'422800000000',12,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2053,'422801','恩施市','422800',3,'422801000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2054,'422802','利川市','422800',3,'422802000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2055,'422822','建始县','422800',3,'422822000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2056,'422823','巴东县','422800',3,'422823000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2057,'422825','宣恩县','422800',3,'422825000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2058,'422826','咸丰县','422800',3,'422826000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2059,'422827','来凤县','422800',3,'422827000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2060,'422828','鹤峰县','422800',3,'422828000000',7,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2061,'429000','省直辖县级行政区划','420000',2,'429000000000',13,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2062,'429004','仙桃市','429000',3,'429004000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2063,'429005','潜江市','429000',3,'429005000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2064,'429006','天门市','429000',3,'429006000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2065,'429021','神农架林区','429000',3,'429021000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2066,'430000','湖南省','0',1,'430000000000',17,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2067,'430100','长沙市','430000',2,'430100000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2068,'430101','市辖区','430100',3,'430101000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2069,'430102','芙蓉区','430100',3,'430102000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2070,'430103','天心区','430100',3,'430103000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2071,'430104','岳麓区','430100',3,'430104000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2072,'430105','开福区','430100',3,'430105000000',4,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2073,'430111','雨花区','430100',3,'430111000000',5,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2074,'430112','望城区','430100',3,'430112000000',6,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2075,'430121','长沙县','430100',3,'430121000000',7,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2076,'430181','浏阳市','430100',3,'430181000000',8,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2077,'430182','宁乡市','430100',3,'430182000000',9,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2078,'430200','株洲市','430000',2,'430200000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2079,'430201','市辖区','430200',3,'430201000000',0,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2080,'430202','荷塘区','430200',3,'430202000000',1,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2081,'430203','芦淞区','430200',3,'430203000000',2,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2082,'430204','石峰区','430200',3,'430204000000',3,0,0,1,'2024-01-23 14:23:46',NULL,NULL,NULL),(2083,'430211','天元区','430200',3,'430211000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2084,'430212','渌口区','430200',3,'430212000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2085,'430223','攸县','430200',3,'430223000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2086,'430224','茶陵县','430200',3,'430224000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2087,'430225','炎陵县','430200',3,'430225000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2088,'430281','醴陵市','430200',3,'430281000000',9,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2089,'430300','湘潭市','430000',2,'430300000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2090,'430301','市辖区','430300',3,'430301000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2091,'430302','雨湖区','430300',3,'430302000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2092,'430304','岳塘区','430300',3,'430304000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2093,'430321','湘潭县','430300',3,'430321000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2094,'430371','湖南湘潭高新技术产业园区','430300',3,'430371000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2095,'430372','湘潭昭山示范区','430300',3,'430372000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2096,'430373','湘潭九华示范区','430300',3,'430373000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2097,'430381','湘乡市','430300',3,'430381000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2098,'430382','韶山市','430300',3,'430382000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2099,'430400','衡阳市','430000',2,'430400000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2100,'430401','市辖区','430400',3,'430401000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2101,'430405','珠晖区','430400',3,'430405000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2102,'430406','雁峰区','430400',3,'430406000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2103,'430407','石鼓区','430400',3,'430407000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2104,'430408','蒸湘区','430400',3,'430408000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2105,'430412','南岳区','430400',3,'430412000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2106,'430421','衡阳县','430400',3,'430421000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2107,'430422','衡南县','430400',3,'430422000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2108,'430423','衡山县','430400',3,'430423000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2109,'430424','衡东县','430400',3,'430424000000',9,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2110,'430426','祁东县','430400',3,'430426000000',10,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2111,'430473','湖南衡阳松木经济开发区','430400',3,'430473000000',11,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2112,'430476','湖南衡阳高新技术产业园区','430400',3,'430476000000',12,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2113,'430481','耒阳市','430400',3,'430481000000',13,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2114,'430482','常宁市','430400',3,'430482000000',14,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2115,'430500','邵阳市','430000',2,'430500000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2116,'430501','市辖区','430500',3,'430501000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2117,'430502','双清区','430500',3,'430502000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2118,'430503','大祥区','430500',3,'430503000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2119,'430511','北塔区','430500',3,'430511000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2120,'430522','新邵县','430500',3,'430522000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2121,'430523','邵阳县','430500',3,'430523000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2122,'430524','隆回县','430500',3,'430524000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2123,'430525','洞口县','430500',3,'430525000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2124,'430527','绥宁县','430500',3,'430527000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2125,'430528','新宁县','430500',3,'430528000000',9,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2126,'430529','城步苗族自治县','430500',3,'430529000000',10,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2127,'430581','武冈市','430500',3,'430581000000',11,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2128,'430582','邵东市','430500',3,'430582000000',12,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2129,'430600','岳阳市','430000',2,'430600000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2130,'430601','市辖区','430600',3,'430601000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2131,'430602','岳阳楼区','430600',3,'430602000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2132,'430603','云溪区','430600',3,'430603000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2133,'430611','君山区','430600',3,'430611000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2134,'430621','岳阳县','430600',3,'430621000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2135,'430623','华容县','430600',3,'430623000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2136,'430624','湘阴县','430600',3,'430624000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2137,'430626','平江县','430600',3,'430626000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2138,'430671','岳阳市屈原管理区','430600',3,'430671000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2139,'430681','汨罗市','430600',3,'430681000000',9,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2140,'430682','临湘市','430600',3,'430682000000',10,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2141,'430700','常德市','430000',2,'430700000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2142,'430701','市辖区','430700',3,'430701000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2143,'430702','武陵区','430700',3,'430702000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2144,'430703','鼎城区','430700',3,'430703000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2145,'430721','安乡县','430700',3,'430721000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2146,'430722','汉寿县','430700',3,'430722000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2147,'430723','澧县','430700',3,'430723000000',5,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2148,'430724','临澧县','430700',3,'430724000000',6,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2149,'430725','桃源县','430700',3,'430725000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2150,'430726','石门县','430700',3,'430726000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2151,'430771','常德市西洞庭管理区','430700',3,'430771000000',9,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2152,'430781','津市市','430700',3,'430781000000',10,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2153,'430800','张家界市','430000',2,'430800000000',7,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2154,'430801','市辖区','430800',3,'430801000000',0,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2155,'430802','永定区','430800',3,'430802000000',1,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2156,'430811','武陵源区','430800',3,'430811000000',2,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2157,'430821','慈利县','430800',3,'430821000000',3,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2158,'430822','桑植县','430800',3,'430822000000',4,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2159,'430900','益阳市','430000',2,'430900000000',8,0,0,1,'2024-01-23 14:23:47',NULL,NULL,NULL),(2160,'430901','市辖区','430900',3,'430901000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2161,'430902','资阳区','430900',3,'430902000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2162,'430903','赫山区','430900',3,'430903000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2163,'430921','南县','430900',3,'430921000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2164,'430922','桃江县','430900',3,'430922000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2165,'430923','安化县','430900',3,'430923000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2166,'430971','益阳市大通湖管理区','430900',3,'430971000000',6,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2167,'430972','湖南益阳高新技术产业园区','430900',3,'430972000000',7,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2168,'430981','沅江市','430900',3,'430981000000',8,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2169,'431000','郴州市','430000',2,'431000000000',9,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2170,'431001','市辖区','431000',3,'431001000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2171,'431002','北湖区','431000',3,'431002000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2172,'431003','苏仙区','431000',3,'431003000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2173,'431021','桂阳县','431000',3,'431021000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2174,'431022','宜章县','431000',3,'431022000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2175,'431023','永兴县','431000',3,'431023000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2176,'431024','嘉禾县','431000',3,'431024000000',6,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2177,'431025','临武县','431000',3,'431025000000',7,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2178,'431026','汝城县','431000',3,'431026000000',8,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2179,'431027','桂东县','431000',3,'431027000000',9,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2180,'431028','安仁县','431000',3,'431028000000',10,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2181,'431081','资兴市','431000',3,'431081000000',11,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2182,'431100','永州市','430000',2,'431100000000',10,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2183,'431101','市辖区','431100',3,'431101000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2184,'431102','零陵区','431100',3,'431102000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2185,'431103','冷水滩区','431100',3,'431103000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2186,'431122','东安县','431100',3,'431122000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2187,'431123','双牌县','431100',3,'431123000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2188,'431124','道县','431100',3,'431124000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2189,'431125','江永县','431100',3,'431125000000',6,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2190,'431126','宁远县','431100',3,'431126000000',7,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2191,'431127','蓝山县','431100',3,'431127000000',8,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2192,'431128','新田县','431100',3,'431128000000',9,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2193,'431129','江华瑶族自治县','431100',3,'431129000000',10,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2194,'431171','永州经济技术开发区','431100',3,'431171000000',11,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2195,'431173','永州市回龙圩管理区','431100',3,'431173000000',12,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2196,'431181','祁阳市','431100',3,'431181000000',13,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2197,'431200','怀化市','430000',2,'431200000000',11,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2198,'431201','市辖区','431200',3,'431201000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2199,'431202','鹤城区','431200',3,'431202000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2200,'431221','中方县','431200',3,'431221000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2201,'431222','沅陵县','431200',3,'431222000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2202,'431223','辰溪县','431200',3,'431223000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2203,'431224','溆浦县','431200',3,'431224000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2204,'431225','会同县','431200',3,'431225000000',6,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2205,'431226','麻阳苗族自治县','431200',3,'431226000000',7,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2206,'431227','新晃侗族自治县','431200',3,'431227000000',8,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2207,'431228','芷江侗族自治县','431200',3,'431228000000',9,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2208,'431229','靖州苗族侗族自治县','431200',3,'431229000000',10,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2209,'431230','通道侗族自治县','431200',3,'431230000000',11,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2210,'431271','怀化市洪江管理区','431200',3,'431271000000',12,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2211,'431281','洪江市','431200',3,'431281000000',13,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2212,'431300','娄底市','430000',2,'431300000000',12,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2213,'431301','市辖区','431300',3,'431301000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2214,'431302','娄星区','431300',3,'431302000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2215,'431321','双峰县','431300',3,'431321000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2216,'431322','新化县','431300',3,'431322000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2217,'431381','冷水江市','431300',3,'431381000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2218,'431382','涟源市','431300',3,'431382000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2219,'433100','湘西土家族苗族自治州','430000',2,'433100000000',13,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2220,'433101','吉首市','433100',3,'433101000000',0,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2221,'433122','泸溪县','433100',3,'433122000000',1,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2222,'433123','凤凰县','433100',3,'433123000000',2,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2223,'433124','花垣县','433100',3,'433124000000',3,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2224,'433125','保靖县','433100',3,'433125000000',4,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2225,'433126','古丈县','433100',3,'433126000000',5,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2226,'433127','永顺县','433100',3,'433127000000',6,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2227,'433130','龙山县','433100',3,'433130000000',7,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2228,'440000','广东省','0',1,'440000000000',18,0,0,1,'2024-01-23 14:23:48',NULL,NULL,NULL),(2229,'440100','广州市','440000',2,'440100000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2230,'440101','市辖区','440100',3,'440101000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2231,'440103','荔湾区','440100',3,'440103000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2232,'440104','越秀区','440100',3,'440104000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2233,'440105','海珠区','440100',3,'440105000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2234,'440106','天河区','440100',3,'440106000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2235,'440111','白云区','440100',3,'440111000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2236,'440112','黄埔区','440100',3,'440112000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2237,'440113','番禺区','440100',3,'440113000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2238,'440114','花都区','440100',3,'440114000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2239,'440115','南沙区','440100',3,'440115000000',9,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2240,'440117','从化区','440100',3,'440117000000',10,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2241,'440118','增城区','440100',3,'440118000000',11,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2242,'440200','韶关市','440000',2,'440200000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2243,'440201','市辖区','440200',3,'440201000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2244,'440203','武江区','440200',3,'440203000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2245,'440204','浈江区','440200',3,'440204000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2246,'440205','曲江区','440200',3,'440205000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2247,'440222','始兴县','440200',3,'440222000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2248,'440224','仁化县','440200',3,'440224000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2249,'440229','翁源县','440200',3,'440229000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2250,'440232','乳源瑶族自治县','440200',3,'440232000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2251,'440233','新丰县','440200',3,'440233000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2252,'440281','乐昌市','440200',3,'440281000000',9,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2253,'440282','南雄市','440200',3,'440282000000',10,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2254,'440300','深圳市','440000',2,'440300000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2255,'440301','市辖区','440300',3,'440301000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2256,'440303','罗湖区','440300',3,'440303000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2257,'440304','福田区','440300',3,'440304000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2258,'440305','南山区','440300',3,'440305000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2259,'440306','宝安区','440300',3,'440306000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2260,'440307','龙岗区','440300',3,'440307000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2261,'440308','盐田区','440300',3,'440308000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2262,'440309','龙华区','440300',3,'440309000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2263,'440310','坪山区','440300',3,'440310000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2264,'440311','光明区','440300',3,'440311000000',9,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2265,'440400','珠海市','440000',2,'440400000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2266,'440401','市辖区','440400',3,'440401000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2267,'440402','香洲区','440400',3,'440402000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2268,'440403','斗门区','440400',3,'440403000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2269,'440404','金湾区','440400',3,'440404000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2270,'440500','汕头市','440000',2,'440500000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2271,'440501','市辖区','440500',3,'440501000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2272,'440507','龙湖区','440500',3,'440507000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2273,'440511','金平区','440500',3,'440511000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2274,'440512','濠江区','440500',3,'440512000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2275,'440513','潮阳区','440500',3,'440513000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2276,'440514','潮南区','440500',3,'440514000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2277,'440515','澄海区','440500',3,'440515000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2278,'440523','南澳县','440500',3,'440523000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2279,'440600','佛山市','440000',2,'440600000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2280,'440601','市辖区','440600',3,'440601000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2281,'440604','禅城区','440600',3,'440604000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2282,'440605','南海区','440600',3,'440605000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2283,'440606','顺德区','440600',3,'440606000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2284,'440607','三水区','440600',3,'440607000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2285,'440608','高明区','440600',3,'440608000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2286,'440700','江门市','440000',2,'440700000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2287,'440701','市辖区','440700',3,'440701000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2288,'440703','蓬江区','440700',3,'440703000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2289,'440704','江海区','440700',3,'440704000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2290,'440705','新会区','440700',3,'440705000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2291,'440781','台山市','440700',3,'440781000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2292,'440783','开平市','440700',3,'440783000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2293,'440784','鹤山市','440700',3,'440784000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2294,'440785','恩平市','440700',3,'440785000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2295,'440800','湛江市','440000',2,'440800000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2296,'440801','市辖区','440800',3,'440801000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2297,'440802','赤坎区','440800',3,'440802000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2298,'440803','霞山区','440800',3,'440803000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2299,'440804','坡头区','440800',3,'440804000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2300,'440811','麻章区','440800',3,'440811000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2301,'440823','遂溪县','440800',3,'440823000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2302,'440825','徐闻县','440800',3,'440825000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2303,'440881','廉江市','440800',3,'440881000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2304,'440882','雷州市','440800',3,'440882000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2305,'440883','吴川市','440800',3,'440883000000',9,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2306,'440900','茂名市','440000',2,'440900000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2307,'440901','市辖区','440900',3,'440901000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2308,'440902','茂南区','440900',3,'440902000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2309,'440904','电白区','440900',3,'440904000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2310,'440981','高州市','440900',3,'440981000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2311,'440982','化州市','440900',3,'440982000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2312,'440983','信宜市','440900',3,'440983000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2313,'441200','肇庆市','440000',2,'441200000000',9,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2314,'441201','市辖区','441200',3,'441201000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2315,'441202','端州区','441200',3,'441202000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2316,'441203','鼎湖区','441200',3,'441203000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2317,'441204','高要区','441200',3,'441204000000',3,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2318,'441223','广宁县','441200',3,'441223000000',4,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2319,'441224','怀集县','441200',3,'441224000000',5,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2320,'441225','封开县','441200',3,'441225000000',6,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2321,'441226','德庆县','441200',3,'441226000000',7,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2322,'441284','四会市','441200',3,'441284000000',8,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2323,'441300','惠州市','440000',2,'441300000000',10,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2324,'441301','市辖区','441300',3,'441301000000',0,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2325,'441302','惠城区','441300',3,'441302000000',1,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2326,'441303','惠阳区','441300',3,'441303000000',2,0,0,1,'2024-01-23 14:23:49',NULL,NULL,NULL),(2327,'441322','博罗县','441300',3,'441322000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2328,'441323','惠东县','441300',3,'441323000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2329,'441324','龙门县','441300',3,'441324000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2330,'441400','梅州市','440000',2,'441400000000',11,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2331,'441401','市辖区','441400',3,'441401000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2332,'441402','梅江区','441400',3,'441402000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2333,'441403','梅县区','441400',3,'441403000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2334,'441422','大埔县','441400',3,'441422000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2335,'441423','丰顺县','441400',3,'441423000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2336,'441424','五华县','441400',3,'441424000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2337,'441426','平远县','441400',3,'441426000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2338,'441427','蕉岭县','441400',3,'441427000000',7,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2339,'441481','兴宁市','441400',3,'441481000000',8,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2340,'441500','汕尾市','440000',2,'441500000000',12,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2341,'441501','市辖区','441500',3,'441501000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2342,'441502','城区','441500',3,'441502000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2343,'441521','海丰县','441500',3,'441521000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2344,'441523','陆河县','441500',3,'441523000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2345,'441581','陆丰市','441500',3,'441581000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2346,'441600','河源市','440000',2,'441600000000',13,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2347,'441601','市辖区','441600',3,'441601000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2348,'441602','源城区','441600',3,'441602000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2349,'441621','紫金县','441600',3,'441621000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2350,'441622','龙川县','441600',3,'441622000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2351,'441623','连平县','441600',3,'441623000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2352,'441624','和平县','441600',3,'441624000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2353,'441625','东源县','441600',3,'441625000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2354,'441700','阳江市','440000',2,'441700000000',14,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2355,'441701','市辖区','441700',3,'441701000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2356,'441702','江城区','441700',3,'441702000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2357,'441704','阳东区','441700',3,'441704000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2358,'441721','阳西县','441700',3,'441721000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2359,'441781','阳春市','441700',3,'441781000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2360,'441800','清远市','440000',2,'441800000000',15,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2361,'441801','市辖区','441800',3,'441801000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2362,'441802','清城区','441800',3,'441802000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2363,'441803','清新区','441800',3,'441803000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2364,'441821','佛冈县','441800',3,'441821000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2365,'441823','阳山县','441800',3,'441823000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2366,'441825','连山壮族瑶族自治县','441800',3,'441825000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2367,'441826','连南瑶族自治县','441800',3,'441826000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2368,'441881','英德市','441800',3,'441881000000',7,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2369,'441882','连州市','441800',3,'441882000000',8,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2370,'441900','东莞市','440000',2,'441900000000',16,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2371,'442000','中山市','440000',2,'442000000000',17,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2372,'445100','潮州市','440000',2,'445100000000',18,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2373,'445101','市辖区','445100',3,'445101000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2374,'445102','湘桥区','445100',3,'445102000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2375,'445103','潮安区','445100',3,'445103000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2376,'445122','饶平县','445100',3,'445122000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2377,'445200','揭阳市','440000',2,'445200000000',19,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2378,'445201','市辖区','445200',3,'445201000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2379,'445202','榕城区','445200',3,'445202000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2380,'445203','揭东区','445200',3,'445203000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2381,'445222','揭西县','445200',3,'445222000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2382,'445224','惠来县','445200',3,'445224000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2383,'445281','普宁市','445200',3,'445281000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2384,'445300','云浮市','440000',2,'445300000000',20,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2385,'445301','市辖区','445300',3,'445301000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2386,'445302','云城区','445300',3,'445302000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2387,'445303','云安区','445300',3,'445303000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2388,'445321','新兴县','445300',3,'445321000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2389,'445322','郁南县','445300',3,'445322000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2390,'445381','罗定市','445300',3,'445381000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2391,'450000','广西壮族自治区','0',1,'450000000000',19,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2392,'450100','南宁市','450000',2,'450100000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2393,'450101','市辖区','450100',3,'450101000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2394,'450102','兴宁区','450100',3,'450102000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2395,'450103','青秀区','450100',3,'450103000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2396,'450105','江南区','450100',3,'450105000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2397,'450107','西乡塘区','450100',3,'450107000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2398,'450108','良庆区','450100',3,'450108000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2399,'450109','邕宁区','450100',3,'450109000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2400,'450110','武鸣区','450100',3,'450110000000',7,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2401,'450123','隆安县','450100',3,'450123000000',8,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2402,'450124','马山县','450100',3,'450124000000',9,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2403,'450125','上林县','450100',3,'450125000000',10,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2404,'450126','宾阳县','450100',3,'450126000000',11,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2405,'450181','横州市','450100',3,'450181000000',12,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2406,'450200','柳州市','450000',2,'450200000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2407,'450201','市辖区','450200',3,'450201000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2408,'450202','城中区','450200',3,'450202000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2409,'450203','鱼峰区','450200',3,'450203000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2410,'450204','柳南区','450200',3,'450204000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2411,'450205','柳北区','450200',3,'450205000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2412,'450206','柳江区','450200',3,'450206000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2413,'450222','柳城县','450200',3,'450222000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2414,'450223','鹿寨县','450200',3,'450223000000',7,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2415,'450224','融安县','450200',3,'450224000000',8,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2416,'450225','融水苗族自治县','450200',3,'450225000000',9,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2417,'450226','三江侗族自治县','450200',3,'450226000000',10,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2418,'450300','桂林市','450000',2,'450300000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2419,'450301','市辖区','450300',3,'450301000000',0,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2420,'450302','秀峰区','450300',3,'450302000000',1,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2421,'450303','叠彩区','450300',3,'450303000000',2,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2422,'450304','象山区','450300',3,'450304000000',3,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2423,'450305','七星区','450300',3,'450305000000',4,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2424,'450311','雁山区','450300',3,'450311000000',5,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2425,'450312','临桂区','450300',3,'450312000000',6,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2426,'450321','阳朔县','450300',3,'450321000000',7,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2427,'450323','灵川县','450300',3,'450323000000',8,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2428,'450324','全州县','450300',3,'450324000000',9,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2429,'450325','兴安县','450300',3,'450325000000',10,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2430,'450326','永福县','450300',3,'450326000000',11,0,0,1,'2024-01-23 14:23:50',NULL,NULL,NULL),(2431,'450327','灌阳县','450300',3,'450327000000',12,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2432,'450328','龙胜各族自治县','450300',3,'450328000000',13,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2433,'450329','资源县','450300',3,'450329000000',14,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2434,'450330','平乐县','450300',3,'450330000000',15,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2435,'450332','恭城瑶族自治县','450300',3,'450332000000',16,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2436,'450381','荔浦市','450300',3,'450381000000',17,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2437,'450400','梧州市','450000',2,'450400000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2438,'450401','市辖区','450400',3,'450401000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2439,'450403','万秀区','450400',3,'450403000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2440,'450405','长洲区','450400',3,'450405000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2441,'450406','龙圩区','450400',3,'450406000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2442,'450421','苍梧县','450400',3,'450421000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2443,'450422','藤县','450400',3,'450422000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2444,'450423','蒙山县','450400',3,'450423000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2445,'450481','岑溪市','450400',3,'450481000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2446,'450500','北海市','450000',2,'450500000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2447,'450501','市辖区','450500',3,'450501000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2448,'450502','海城区','450500',3,'450502000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2449,'450503','银海区','450500',3,'450503000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2450,'450512','铁山港区','450500',3,'450512000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2451,'450521','合浦县','450500',3,'450521000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2452,'450600','防城港市','450000',2,'450600000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2453,'450601','市辖区','450600',3,'450601000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2454,'450602','港口区','450600',3,'450602000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2455,'450603','防城区','450600',3,'450603000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2456,'450621','上思县','450600',3,'450621000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2457,'450681','东兴市','450600',3,'450681000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2458,'450700','钦州市','450000',2,'450700000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2459,'450701','市辖区','450700',3,'450701000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2460,'450702','钦南区','450700',3,'450702000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2461,'450703','钦北区','450700',3,'450703000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2462,'450721','灵山县','450700',3,'450721000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2463,'450722','浦北县','450700',3,'450722000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2464,'450800','贵港市','450000',2,'450800000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2465,'450801','市辖区','450800',3,'450801000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2466,'450802','港北区','450800',3,'450802000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2467,'450803','港南区','450800',3,'450803000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2468,'450804','覃塘区','450800',3,'450804000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2469,'450821','平南县','450800',3,'450821000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2470,'450881','桂平市','450800',3,'450881000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2471,'450900','玉林市','450000',2,'450900000000',8,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2472,'450901','市辖区','450900',3,'450901000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2473,'450902','玉州区','450900',3,'450902000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2474,'450903','福绵区','450900',3,'450903000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2475,'450921','容县','450900',3,'450921000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2476,'450922','陆川县','450900',3,'450922000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2477,'450923','博白县','450900',3,'450923000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2478,'450924','兴业县','450900',3,'450924000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2479,'450981','北流市','450900',3,'450981000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2480,'451000','百色市','450000',2,'451000000000',9,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2481,'451001','市辖区','451000',3,'451001000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2482,'451002','右江区','451000',3,'451002000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2483,'451003','田阳区','451000',3,'451003000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2484,'451022','田东县','451000',3,'451022000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2485,'451024','德保县','451000',3,'451024000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2486,'451026','那坡县','451000',3,'451026000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2487,'451027','凌云县','451000',3,'451027000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2488,'451028','乐业县','451000',3,'451028000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2489,'451029','田林县','451000',3,'451029000000',8,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2490,'451030','西林县','451000',3,'451030000000',9,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2491,'451031','隆林各族自治县','451000',3,'451031000000',10,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2492,'451081','靖西市','451000',3,'451081000000',11,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2493,'451082','平果市','451000',3,'451082000000',12,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2494,'451100','贺州市','450000',2,'451100000000',10,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2495,'451101','市辖区','451100',3,'451101000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2496,'451102','八步区','451100',3,'451102000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2497,'451103','平桂区','451100',3,'451103000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2498,'451121','昭平县','451100',3,'451121000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2499,'451122','钟山县','451100',3,'451122000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2500,'451123','富川瑶族自治县','451100',3,'451123000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2501,'451200','河池市','450000',2,'451200000000',11,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2502,'451201','市辖区','451200',3,'451201000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2503,'451202','金城江区','451200',3,'451202000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2504,'451203','宜州区','451200',3,'451203000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2505,'451221','南丹县','451200',3,'451221000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2506,'451222','天峨县','451200',3,'451222000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2507,'451223','凤山县','451200',3,'451223000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2508,'451224','东兰县','451200',3,'451224000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2509,'451225','罗城仫佬族自治县','451200',3,'451225000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2510,'451226','环江毛南族自治县','451200',3,'451226000000',8,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2511,'451227','巴马瑶族自治县','451200',3,'451227000000',9,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2512,'451228','都安瑶族自治县','451200',3,'451228000000',10,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2513,'451229','大化瑶族自治县','451200',3,'451229000000',11,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2514,'451300','来宾市','450000',2,'451300000000',12,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2515,'451301','市辖区','451300',3,'451301000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2516,'451302','兴宾区','451300',3,'451302000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2517,'451321','忻城县','451300',3,'451321000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2518,'451322','象州县','451300',3,'451322000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2519,'451323','武宣县','451300',3,'451323000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2520,'451324','金秀瑶族自治县','451300',3,'451324000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2521,'451381','合山市','451300',3,'451381000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2522,'451400','崇左市','450000',2,'451400000000',13,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2523,'451401','市辖区','451400',3,'451401000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2524,'451402','江州区','451400',3,'451402000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2525,'451421','扶绥县','451400',3,'451421000000',2,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2526,'451422','宁明县','451400',3,'451422000000',3,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2527,'451423','龙州县','451400',3,'451423000000',4,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2528,'451424','大新县','451400',3,'451424000000',5,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2529,'451425','天等县','451400',3,'451425000000',6,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2530,'451481','凭祥市','451400',3,'451481000000',7,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2531,'460000','海南省','0',1,'460000000000',20,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2532,'460100','海口市','460000',2,'460100000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2533,'460101','市辖区','460100',3,'460101000000',0,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2534,'460105','秀英区','460100',3,'460105000000',1,0,0,1,'2024-01-23 14:23:51',NULL,NULL,NULL),(2535,'460106','龙华区','460100',3,'460106000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2536,'460107','琼山区','460100',3,'460107000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2537,'460108','美兰区','460100',3,'460108000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2538,'460200','三亚市','460000',2,'460200000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2539,'460201','市辖区','460200',3,'460201000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2540,'460202','海棠区','460200',3,'460202000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2541,'460203','吉阳区','460200',3,'460203000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2542,'460204','天涯区','460200',3,'460204000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2543,'460205','崖州区','460200',3,'460205000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2544,'460300','三沙市','460000',2,'460300000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2545,'460321','西沙群岛','460300',3,'460321000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2546,'460322','南沙群岛','460300',3,'460322000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2547,'460323','中沙群岛的岛礁及其海域','460300',3,'460323000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2548,'460400','儋州市','460000',2,'460400000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2549,'469000','省直辖县级行政区划','460000',2,'469000000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2550,'469001','五指山市','469000',3,'469001000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2551,'469002','琼海市','469000',3,'469002000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2552,'469005','文昌市','469000',3,'469005000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2553,'469006','万宁市','469000',3,'469006000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2554,'469007','东方市','469000',3,'469007000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2555,'469021','定安县','469000',3,'469021000000',5,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2556,'469022','屯昌县','469000',3,'469022000000',6,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2557,'469023','澄迈县','469000',3,'469023000000',7,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2558,'469024','临高县','469000',3,'469024000000',8,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2559,'469025','白沙黎族自治县','469000',3,'469025000000',9,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2560,'469026','昌江黎族自治县','469000',3,'469026000000',10,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2561,'469027','乐东黎族自治县','469000',3,'469027000000',11,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2562,'469028','陵水黎族自治县','469000',3,'469028000000',12,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2563,'469029','保亭黎族苗族自治县','469000',3,'469029000000',13,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2564,'469030','琼中黎族苗族自治县','469000',3,'469030000000',14,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2565,'500000','重庆市','0',1,'500000000000',21,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2566,'500100','市辖区','500000',2,'500100000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2567,'500101','万州区','500100',3,'500101000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2568,'500102','涪陵区','500100',3,'500102000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2569,'500103','渝中区','500100',3,'500103000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2570,'500104','大渡口区','500100',3,'500104000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2571,'500105','江北区','500100',3,'500105000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2572,'500106','沙坪坝区','500100',3,'500106000000',5,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2573,'500107','九龙坡区','500100',3,'500107000000',6,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2574,'500108','南岸区','500100',3,'500108000000',7,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2575,'500109','北碚区','500100',3,'500109000000',8,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2576,'500110','綦江区','500100',3,'500110000000',9,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2577,'500111','大足区','500100',3,'500111000000',10,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2578,'500112','渝北区','500100',3,'500112000000',11,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2579,'500113','巴南区','500100',3,'500113000000',12,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2580,'500114','黔江区','500100',3,'500114000000',13,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2581,'500115','长寿区','500100',3,'500115000000',14,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2582,'500116','江津区','500100',3,'500116000000',15,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2583,'500117','合川区','500100',3,'500117000000',16,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2584,'500118','永川区','500100',3,'500118000000',17,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2585,'500119','南川区','500100',3,'500119000000',18,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2586,'500120','璧山区','500100',3,'500120000000',19,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2587,'500151','铜梁区','500100',3,'500151000000',20,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2588,'500152','潼南区','500100',3,'500152000000',21,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2589,'500153','荣昌区','500100',3,'500153000000',22,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2590,'500154','开州区','500100',3,'500154000000',23,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2591,'500155','梁平区','500100',3,'500155000000',24,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2592,'500156','武隆区','500100',3,'500156000000',25,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2593,'500200','县','500000',2,'500200000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2594,'500229','城口县','500200',3,'500229000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2595,'500230','丰都县','500200',3,'500230000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2596,'500231','垫江县','500200',3,'500231000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2597,'500233','忠县','500200',3,'500233000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2598,'500235','云阳县','500200',3,'500235000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2599,'500236','奉节县','500200',3,'500236000000',5,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2600,'500237','巫山县','500200',3,'500237000000',6,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2601,'500238','巫溪县','500200',3,'500238000000',7,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2602,'500240','石柱土家族自治县','500200',3,'500240000000',8,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2603,'500241','秀山土家族苗族自治县','500200',3,'500241000000',9,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2604,'500242','酉阳土家族苗族自治县','500200',3,'500242000000',10,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2605,'500243','彭水苗族土家族自治县','500200',3,'500243000000',11,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2606,'510000','四川省','0',1,'510000000000',22,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2607,'510100','成都市','510000',2,'510100000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2608,'510101','市辖区','510100',3,'510101000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2609,'510104','锦江区','510100',3,'510104000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2610,'510105','青羊区','510100',3,'510105000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2611,'510106','金牛区','510100',3,'510106000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2612,'510107','武侯区','510100',3,'510107000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2613,'510108','成华区','510100',3,'510108000000',5,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2614,'510112','龙泉驿区','510100',3,'510112000000',6,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2615,'510113','青白江区','510100',3,'510113000000',7,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2616,'510114','新都区','510100',3,'510114000000',8,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2617,'510115','温江区','510100',3,'510115000000',9,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2618,'510116','双流区','510100',3,'510116000000',10,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2619,'510117','郫都区','510100',3,'510117000000',11,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2620,'510118','新津区','510100',3,'510118000000',12,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2621,'510121','金堂县','510100',3,'510121000000',13,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2622,'510129','大邑县','510100',3,'510129000000',14,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2623,'510131','蒲江县','510100',3,'510131000000',15,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2624,'510181','都江堰市','510100',3,'510181000000',16,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2625,'510182','彭州市','510100',3,'510182000000',17,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2626,'510183','邛崃市','510100',3,'510183000000',18,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2627,'510184','崇州市','510100',3,'510184000000',19,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2628,'510185','简阳市','510100',3,'510185000000',20,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2629,'510300','自贡市','510000',2,'510300000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2630,'510301','市辖区','510300',3,'510301000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2631,'510302','自流井区','510300',3,'510302000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2632,'510303','贡井区','510300',3,'510303000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2633,'510304','大安区','510300',3,'510304000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2634,'510311','沿滩区','510300',3,'510311000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2635,'510321','荣县','510300',3,'510321000000',5,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2636,'510322','富顺县','510300',3,'510322000000',6,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2637,'510400','攀枝花市','510000',2,'510400000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2638,'510401','市辖区','510400',3,'510401000000',0,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2639,'510402','东区','510400',3,'510402000000',1,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2640,'510403','西区','510400',3,'510403000000',2,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2641,'510411','仁和区','510400',3,'510411000000',3,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2642,'510421','米易县','510400',3,'510421000000',4,0,0,1,'2024-01-23 14:23:52',NULL,NULL,NULL),(2643,'510422','盐边县','510400',3,'510422000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2644,'510500','泸州市','510000',2,'510500000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2645,'510501','市辖区','510500',3,'510501000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2646,'510502','江阳区','510500',3,'510502000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2647,'510503','纳溪区','510500',3,'510503000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2648,'510504','龙马潭区','510500',3,'510504000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2649,'510521','泸县','510500',3,'510521000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2650,'510522','合江县','510500',3,'510522000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2651,'510524','叙永县','510500',3,'510524000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2652,'510525','古蔺县','510500',3,'510525000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2653,'510600','德阳市','510000',2,'510600000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2654,'510601','市辖区','510600',3,'510601000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2655,'510603','旌阳区','510600',3,'510603000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2656,'510604','罗江区','510600',3,'510604000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2657,'510623','中江县','510600',3,'510623000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2658,'510681','广汉市','510600',3,'510681000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2659,'510682','什邡市','510600',3,'510682000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2660,'510683','绵竹市','510600',3,'510683000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2661,'510700','绵阳市','510000',2,'510700000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2662,'510701','市辖区','510700',3,'510701000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2663,'510703','涪城区','510700',3,'510703000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2664,'510704','游仙区','510700',3,'510704000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2665,'510705','安州区','510700',3,'510705000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2666,'510722','三台县','510700',3,'510722000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2667,'510723','盐亭县','510700',3,'510723000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2668,'510725','梓潼县','510700',3,'510725000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2669,'510726','北川羌族自治县','510700',3,'510726000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2670,'510727','平武县','510700',3,'510727000000',8,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2671,'510781','江油市','510700',3,'510781000000',9,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2672,'510800','广元市','510000',2,'510800000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2673,'510801','市辖区','510800',3,'510801000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2674,'510802','利州区','510800',3,'510802000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2675,'510811','昭化区','510800',3,'510811000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2676,'510812','朝天区','510800',3,'510812000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2677,'510821','旺苍县','510800',3,'510821000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2678,'510822','青川县','510800',3,'510822000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2679,'510823','剑阁县','510800',3,'510823000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2680,'510824','苍溪县','510800',3,'510824000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2681,'510900','遂宁市','510000',2,'510900000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2682,'510901','市辖区','510900',3,'510901000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2683,'510903','船山区','510900',3,'510903000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2684,'510904','安居区','510900',3,'510904000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2685,'510921','蓬溪县','510900',3,'510921000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2686,'510923','大英县','510900',3,'510923000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2687,'510981','射洪市','510900',3,'510981000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2688,'511000','内江市','510000',2,'511000000000',8,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2689,'511001','市辖区','511000',3,'511001000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2690,'511002','市中区','511000',3,'511002000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2691,'511011','东兴区','511000',3,'511011000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2692,'511024','威远县','511000',3,'511024000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2693,'511025','资中县','511000',3,'511025000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2694,'511083','隆昌市','511000',3,'511083000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2695,'511100','乐山市','510000',2,'511100000000',9,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2696,'511101','市辖区','511100',3,'511101000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2697,'511102','市中区','511100',3,'511102000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2698,'511111','沙湾区','511100',3,'511111000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2699,'511112','五通桥区','511100',3,'511112000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2700,'511113','金口河区','511100',3,'511113000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2701,'511123','犍为县','511100',3,'511123000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2702,'511124','井研县','511100',3,'511124000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2703,'511126','夹江县','511100',3,'511126000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2704,'511129','沐川县','511100',3,'511129000000',8,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2705,'511132','峨边彝族自治县','511100',3,'511132000000',9,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2706,'511133','马边彝族自治县','511100',3,'511133000000',10,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2707,'511181','峨眉山市','511100',3,'511181000000',11,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2708,'511300','南充市','510000',2,'511300000000',10,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2709,'511301','市辖区','511300',3,'511301000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2710,'511302','顺庆区','511300',3,'511302000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2711,'511303','高坪区','511300',3,'511303000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2712,'511304','嘉陵区','511300',3,'511304000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2713,'511321','南部县','511300',3,'511321000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2714,'511322','营山县','511300',3,'511322000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2715,'511323','蓬安县','511300',3,'511323000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2716,'511324','仪陇县','511300',3,'511324000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2717,'511325','西充县','511300',3,'511325000000',8,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2718,'511381','阆中市','511300',3,'511381000000',9,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2719,'511400','眉山市','510000',2,'511400000000',11,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2720,'511401','市辖区','511400',3,'511401000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2721,'511402','东坡区','511400',3,'511402000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2722,'511403','彭山区','511400',3,'511403000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2723,'511421','仁寿县','511400',3,'511421000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2724,'511423','洪雅县','511400',3,'511423000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2725,'511424','丹棱县','511400',3,'511424000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2726,'511425','青神县','511400',3,'511425000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2727,'511500','宜宾市','510000',2,'511500000000',12,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2728,'511501','市辖区','511500',3,'511501000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2729,'511502','翠屏区','511500',3,'511502000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2730,'511503','南溪区','511500',3,'511503000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2731,'511504','叙州区','511500',3,'511504000000',3,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2732,'511523','江安县','511500',3,'511523000000',4,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2733,'511524','长宁县','511500',3,'511524000000',5,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2734,'511525','高县','511500',3,'511525000000',6,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2735,'511526','珙县','511500',3,'511526000000',7,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2736,'511527','筠连县','511500',3,'511527000000',8,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2737,'511528','兴文县','511500',3,'511528000000',9,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2738,'511529','屏山县','511500',3,'511529000000',10,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2739,'511600','广安市','510000',2,'511600000000',13,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2740,'511601','市辖区','511600',3,'511601000000',0,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2741,'511602','广安区','511600',3,'511602000000',1,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2742,'511603','前锋区','511600',3,'511603000000',2,0,0,1,'2024-01-23 14:23:53',NULL,NULL,NULL),(2743,'511621','岳池县','511600',3,'511621000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2744,'511622','武胜县','511600',3,'511622000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2745,'511623','邻水县','511600',3,'511623000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2746,'511681','华蓥市','511600',3,'511681000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2747,'511700','达州市','510000',2,'511700000000',14,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2748,'511701','市辖区','511700',3,'511701000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2749,'511702','通川区','511700',3,'511702000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2750,'511703','达川区','511700',3,'511703000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2751,'511722','宣汉县','511700',3,'511722000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2752,'511723','开江县','511700',3,'511723000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2753,'511724','大竹县','511700',3,'511724000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2754,'511725','渠县','511700',3,'511725000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2755,'511781','万源市','511700',3,'511781000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2756,'511800','雅安市','510000',2,'511800000000',15,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2757,'511801','市辖区','511800',3,'511801000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2758,'511802','雨城区','511800',3,'511802000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2759,'511803','名山区','511800',3,'511803000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2760,'511822','荥经县','511800',3,'511822000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2761,'511823','汉源县','511800',3,'511823000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2762,'511824','石棉县','511800',3,'511824000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2763,'511825','天全县','511800',3,'511825000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2764,'511826','芦山县','511800',3,'511826000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2765,'511827','宝兴县','511800',3,'511827000000',8,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2766,'511900','巴中市','510000',2,'511900000000',16,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2767,'511901','市辖区','511900',3,'511901000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2768,'511902','巴州区','511900',3,'511902000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2769,'511903','恩阳区','511900',3,'511903000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2770,'511921','通江县','511900',3,'511921000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2771,'511922','南江县','511900',3,'511922000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2772,'511923','平昌县','511900',3,'511923000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2773,'512000','资阳市','510000',2,'512000000000',17,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2774,'512001','市辖区','512000',3,'512001000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2775,'512002','雁江区','512000',3,'512002000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2776,'512021','安岳县','512000',3,'512021000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2777,'512022','乐至县','512000',3,'512022000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2778,'513200','阿坝藏族羌族自治州','510000',2,'513200000000',18,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2779,'513201','马尔康市','513200',3,'513201000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2780,'513221','汶川县','513200',3,'513221000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2781,'513222','理县','513200',3,'513222000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2782,'513223','茂县','513200',3,'513223000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2783,'513224','松潘县','513200',3,'513224000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2784,'513225','九寨沟县','513200',3,'513225000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2785,'513226','金川县','513200',3,'513226000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2786,'513227','小金县','513200',3,'513227000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2787,'513228','黑水县','513200',3,'513228000000',8,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2788,'513230','壤塘县','513200',3,'513230000000',9,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2789,'513231','阿坝县','513200',3,'513231000000',10,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2790,'513232','若尔盖县','513200',3,'513232000000',11,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2791,'513233','红原县','513200',3,'513233000000',12,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2792,'513300','甘孜藏族自治州','510000',2,'513300000000',19,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2793,'513301','康定市','513300',3,'513301000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2794,'513322','泸定县','513300',3,'513322000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2795,'513323','丹巴县','513300',3,'513323000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2796,'513324','九龙县','513300',3,'513324000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2797,'513325','雅江县','513300',3,'513325000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2798,'513326','道孚县','513300',3,'513326000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2799,'513327','炉霍县','513300',3,'513327000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2800,'513328','甘孜县','513300',3,'513328000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2801,'513329','新龙县','513300',3,'513329000000',8,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2802,'513330','德格县','513300',3,'513330000000',9,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2803,'513331','白玉县','513300',3,'513331000000',10,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2804,'513332','石渠县','513300',3,'513332000000',11,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2805,'513333','色达县','513300',3,'513333000000',12,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2806,'513334','理塘县','513300',3,'513334000000',13,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2807,'513335','巴塘县','513300',3,'513335000000',14,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2808,'513336','乡城县','513300',3,'513336000000',15,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2809,'513337','稻城县','513300',3,'513337000000',16,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2810,'513338','得荣县','513300',3,'513338000000',17,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2811,'513400','凉山彝族自治州','510000',2,'513400000000',20,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2812,'513401','西昌市','513400',3,'513401000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2813,'513402','会理市','513400',3,'513402000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2814,'513422','木里藏族自治县','513400',3,'513422000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2815,'513423','盐源县','513400',3,'513423000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2816,'513424','德昌县','513400',3,'513424000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2817,'513426','会东县','513400',3,'513426000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2818,'513427','宁南县','513400',3,'513427000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2819,'513428','普格县','513400',3,'513428000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2820,'513429','布拖县','513400',3,'513429000000',8,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2821,'513430','金阳县','513400',3,'513430000000',9,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2822,'513431','昭觉县','513400',3,'513431000000',10,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2823,'513432','喜德县','513400',3,'513432000000',11,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2824,'513433','冕宁县','513400',3,'513433000000',12,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2825,'513434','越西县','513400',3,'513434000000',13,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2826,'513435','甘洛县','513400',3,'513435000000',14,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2827,'513436','美姑县','513400',3,'513436000000',15,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2828,'513437','雷波县','513400',3,'513437000000',16,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2829,'520000','贵州省','0',1,'520000000000',23,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2830,'520100','贵阳市','520000',2,'520100000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2831,'520101','市辖区','520100',3,'520101000000',0,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2832,'520102','南明区','520100',3,'520102000000',1,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2833,'520103','云岩区','520100',3,'520103000000',2,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2834,'520111','花溪区','520100',3,'520111000000',3,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2835,'520112','乌当区','520100',3,'520112000000',4,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2836,'520113','白云区','520100',3,'520113000000',5,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2837,'520115','观山湖区','520100',3,'520115000000',6,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2838,'520121','开阳县','520100',3,'520121000000',7,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2839,'520122','息烽县','520100',3,'520122000000',8,0,0,1,'2024-01-23 14:23:54',NULL,NULL,NULL),(2840,'520123','修文县','520100',3,'520123000000',9,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2841,'520181','清镇市','520100',3,'520181000000',10,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2842,'520200','六盘水市','520000',2,'520200000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2843,'520201','钟山区','520200',3,'520201000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2844,'520203','六枝特区','520200',3,'520203000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2845,'520204','水城区','520200',3,'520204000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2846,'520281','盘州市','520200',3,'520281000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2847,'520300','遵义市','520000',2,'520300000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2848,'520301','市辖区','520300',3,'520301000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2849,'520302','红花岗区','520300',3,'520302000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2850,'520303','汇川区','520300',3,'520303000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2851,'520304','播州区','520300',3,'520304000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2852,'520322','桐梓县','520300',3,'520322000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2853,'520323','绥阳县','520300',3,'520323000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2854,'520324','正安县','520300',3,'520324000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2855,'520325','道真仡佬族苗族自治县','520300',3,'520325000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2856,'520326','务川仡佬族苗族自治县','520300',3,'520326000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2857,'520327','凤冈县','520300',3,'520327000000',9,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2858,'520328','湄潭县','520300',3,'520328000000',10,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2859,'520329','余庆县','520300',3,'520329000000',11,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2860,'520330','习水县','520300',3,'520330000000',12,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2861,'520381','赤水市','520300',3,'520381000000',13,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2862,'520382','仁怀市','520300',3,'520382000000',14,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2863,'520400','安顺市','520000',2,'520400000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2864,'520401','市辖区','520400',3,'520401000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2865,'520402','西秀区','520400',3,'520402000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2866,'520403','平坝区','520400',3,'520403000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2867,'520422','普定县','520400',3,'520422000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2868,'520423','镇宁布依族苗族自治县','520400',3,'520423000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2869,'520424','关岭布依族苗族自治县','520400',3,'520424000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2870,'520425','紫云苗族布依族自治县','520400',3,'520425000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2871,'520500','毕节市','520000',2,'520500000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2872,'520501','市辖区','520500',3,'520501000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2873,'520502','七星关区','520500',3,'520502000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2874,'520521','大方县','520500',3,'520521000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2875,'520523','金沙县','520500',3,'520523000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2876,'520524','织金县','520500',3,'520524000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2877,'520525','纳雍县','520500',3,'520525000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2878,'520526','威宁彝族回族苗族自治县','520500',3,'520526000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2879,'520527','赫章县','520500',3,'520527000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2880,'520581','黔西市','520500',3,'520581000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2881,'520600','铜仁市','520000',2,'520600000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2882,'520601','市辖区','520600',3,'520601000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2883,'520602','碧江区','520600',3,'520602000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2884,'520603','万山区','520600',3,'520603000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2885,'520621','江口县','520600',3,'520621000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2886,'520622','玉屏侗族自治县','520600',3,'520622000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2887,'520623','石阡县','520600',3,'520623000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2888,'520624','思南县','520600',3,'520624000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2889,'520625','印江土家族苗族自治县','520600',3,'520625000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2890,'520626','德江县','520600',3,'520626000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2891,'520627','沿河土家族自治县','520600',3,'520627000000',9,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2892,'520628','松桃苗族自治县','520600',3,'520628000000',10,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2893,'522300','黔西南布依族苗族自治州','520000',2,'522300000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2894,'522301','兴义市','522300',3,'522301000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2895,'522302','兴仁市','522300',3,'522302000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2896,'522323','普安县','522300',3,'522323000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2897,'522324','晴隆县','522300',3,'522324000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2898,'522325','贞丰县','522300',3,'522325000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2899,'522326','望谟县','522300',3,'522326000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2900,'522327','册亨县','522300',3,'522327000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2901,'522328','安龙县','522300',3,'522328000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2902,'522600','黔东南苗族侗族自治州','520000',2,'522600000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2903,'522601','凯里市','522600',3,'522601000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2904,'522622','黄平县','522600',3,'522622000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2905,'522623','施秉县','522600',3,'522623000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2906,'522624','三穗县','522600',3,'522624000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2907,'522625','镇远县','522600',3,'522625000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2908,'522626','岑巩县','522600',3,'522626000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2909,'522627','天柱县','522600',3,'522627000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2910,'522628','锦屏县','522600',3,'522628000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2911,'522629','剑河县','522600',3,'522629000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2912,'522630','台江县','522600',3,'522630000000',9,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2913,'522631','黎平县','522600',3,'522631000000',10,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2914,'522632','榕江县','522600',3,'522632000000',11,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2915,'522633','从江县','522600',3,'522633000000',12,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2916,'522634','雷山县','522600',3,'522634000000',13,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2917,'522635','麻江县','522600',3,'522635000000',14,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2918,'522636','丹寨县','522600',3,'522636000000',15,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2919,'522700','黔南布依族苗族自治州','520000',2,'522700000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2920,'522701','都匀市','522700',3,'522701000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2921,'522702','福泉市','522700',3,'522702000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2922,'522722','荔波县','522700',3,'522722000000',2,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2923,'522723','贵定县','522700',3,'522723000000',3,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2924,'522725','瓮安县','522700',3,'522725000000',4,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2925,'522726','独山县','522700',3,'522726000000',5,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2926,'522727','平塘县','522700',3,'522727000000',6,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2927,'522728','罗甸县','522700',3,'522728000000',7,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2928,'522729','长顺县','522700',3,'522729000000',8,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2929,'522730','龙里县','522700',3,'522730000000',9,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2930,'522731','惠水县','522700',3,'522731000000',10,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2931,'522732','三都水族自治县','522700',3,'522732000000',11,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2932,'530000','云南省','0',1,'530000000000',24,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2933,'530100','昆明市','530000',2,'530100000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2934,'530101','市辖区','530100',3,'530101000000',0,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2935,'530102','五华区','530100',3,'530102000000',1,0,0,1,'2024-01-23 14:23:55',NULL,NULL,NULL),(2936,'530103','盘龙区','530100',3,'530103000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2937,'530111','官渡区','530100',3,'530111000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2938,'530112','西山区','530100',3,'530112000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2939,'530113','东川区','530100',3,'530113000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2940,'530114','呈贡区','530100',3,'530114000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2941,'530115','晋宁区','530100',3,'530115000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2942,'530124','富民县','530100',3,'530124000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2943,'530125','宜良县','530100',3,'530125000000',9,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2944,'530126','石林彝族自治县','530100',3,'530126000000',10,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2945,'530127','嵩明县','530100',3,'530127000000',11,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2946,'530128','禄劝彝族苗族自治县','530100',3,'530128000000',12,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2947,'530129','寻甸回族彝族自治县','530100',3,'530129000000',13,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2948,'530181','安宁市','530100',3,'530181000000',14,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2949,'530300','曲靖市','530000',2,'530300000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2950,'530301','市辖区','530300',3,'530301000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2951,'530302','麒麟区','530300',3,'530302000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2952,'530303','沾益区','530300',3,'530303000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2953,'530304','马龙区','530300',3,'530304000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2954,'530322','陆良县','530300',3,'530322000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2955,'530323','师宗县','530300',3,'530323000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2956,'530324','罗平县','530300',3,'530324000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2957,'530325','富源县','530300',3,'530325000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2958,'530326','会泽县','530300',3,'530326000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2959,'530381','宣威市','530300',3,'530381000000',9,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2960,'530400','玉溪市','530000',2,'530400000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2961,'530401','市辖区','530400',3,'530401000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2962,'530402','红塔区','530400',3,'530402000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2963,'530403','江川区','530400',3,'530403000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2964,'530423','通海县','530400',3,'530423000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2965,'530424','华宁县','530400',3,'530424000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2966,'530425','易门县','530400',3,'530425000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2967,'530426','峨山彝族自治县','530400',3,'530426000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2968,'530427','新平彝族傣族自治县','530400',3,'530427000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2969,'530428','元江哈尼族彝族傣族自治县','530400',3,'530428000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2970,'530481','澄江市','530400',3,'530481000000',9,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2971,'530500','保山市','530000',2,'530500000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2972,'530501','市辖区','530500',3,'530501000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2973,'530502','隆阳区','530500',3,'530502000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2974,'530521','施甸县','530500',3,'530521000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2975,'530523','龙陵县','530500',3,'530523000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2976,'530524','昌宁县','530500',3,'530524000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2977,'530581','腾冲市','530500',3,'530581000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2978,'530600','昭通市','530000',2,'530600000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2979,'530601','市辖区','530600',3,'530601000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2980,'530602','昭阳区','530600',3,'530602000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2981,'530621','鲁甸县','530600',3,'530621000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2982,'530622','巧家县','530600',3,'530622000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2983,'530623','盐津县','530600',3,'530623000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2984,'530624','大关县','530600',3,'530624000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2985,'530625','永善县','530600',3,'530625000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2986,'530626','绥江县','530600',3,'530626000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2987,'530627','镇雄县','530600',3,'530627000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2988,'530628','彝良县','530600',3,'530628000000',9,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2989,'530629','威信县','530600',3,'530629000000',10,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2990,'530681','水富市','530600',3,'530681000000',11,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2991,'530700','丽江市','530000',2,'530700000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2992,'530701','市辖区','530700',3,'530701000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2993,'530702','古城区','530700',3,'530702000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2994,'530721','玉龙纳西族自治县','530700',3,'530721000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2995,'530722','永胜县','530700',3,'530722000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2996,'530723','华坪县','530700',3,'530723000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2997,'530724','宁蒗彝族自治县','530700',3,'530724000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2998,'530800','普洱市','530000',2,'530800000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(2999,'530801','市辖区','530800',3,'530801000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3000,'530802','思茅区','530800',3,'530802000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3001,'530821','宁洱哈尼族彝族自治县','530800',3,'530821000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3002,'530822','墨江哈尼族自治县','530800',3,'530822000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3003,'530823','景东彝族自治县','530800',3,'530823000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3004,'530824','景谷傣族彝族自治县','530800',3,'530824000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3005,'530825','镇沅彝族哈尼族拉祜族自治县','530800',3,'530825000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3006,'530826','江城哈尼族彝族自治县','530800',3,'530826000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3007,'530827','孟连傣族拉祜族佤族自治县','530800',3,'530827000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3008,'530828','澜沧拉祜族自治县','530800',3,'530828000000',9,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3009,'530829','西盟佤族自治县','530800',3,'530829000000',10,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3010,'530900','临沧市','530000',2,'530900000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3011,'530901','市辖区','530900',3,'530901000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3012,'530902','临翔区','530900',3,'530902000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3013,'530921','凤庆县','530900',3,'530921000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3014,'530922','云县','530900',3,'530922000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3015,'530923','永德县','530900',3,'530923000000',4,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3016,'530924','镇康县','530900',3,'530924000000',5,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3017,'530925','双江拉祜族佤族布朗族傣族自治县','530900',3,'530925000000',6,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3018,'530926','耿马傣族佤族自治县','530900',3,'530926000000',7,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3019,'530927','沧源佤族自治县','530900',3,'530927000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3020,'532300','楚雄彝族自治州','530000',2,'532300000000',8,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3021,'532301','楚雄市','532300',3,'532301000000',0,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3022,'532302','禄丰市','532300',3,'532302000000',1,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3023,'532322','双柏县','532300',3,'532322000000',2,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3024,'532323','牟定县','532300',3,'532323000000',3,0,0,1,'2024-01-23 14:23:56',NULL,NULL,NULL),(3025,'532324','南华县','532300',3,'532324000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3026,'532325','姚安县','532300',3,'532325000000',5,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3027,'532326','大姚县','532300',3,'532326000000',6,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3028,'532327','永仁县','532300',3,'532327000000',7,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3029,'532328','元谋县','532300',3,'532328000000',8,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3030,'532329','武定县','532300',3,'532329000000',9,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3031,'532500','红河哈尼族彝族自治州','530000',2,'532500000000',9,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3032,'532501','个旧市','532500',3,'532501000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3033,'532502','开远市','532500',3,'532502000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3034,'532503','蒙自市','532500',3,'532503000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3035,'532504','弥勒市','532500',3,'532504000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3036,'532523','屏边苗族自治县','532500',3,'532523000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3037,'532524','建水县','532500',3,'532524000000',5,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3038,'532525','石屏县','532500',3,'532525000000',6,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3039,'532527','泸西县','532500',3,'532527000000',7,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3040,'532528','元阳县','532500',3,'532528000000',8,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3041,'532529','红河县','532500',3,'532529000000',9,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3042,'532530','金平苗族瑶族傣族自治县','532500',3,'532530000000',10,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3043,'532531','绿春县','532500',3,'532531000000',11,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3044,'532532','河口瑶族自治县','532500',3,'532532000000',12,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3045,'532600','文山壮族苗族自治州','530000',2,'532600000000',10,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3046,'532601','文山市','532600',3,'532601000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3047,'532622','砚山县','532600',3,'532622000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3048,'532623','西畴县','532600',3,'532623000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3049,'532624','麻栗坡县','532600',3,'532624000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3050,'532625','马关县','532600',3,'532625000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3051,'532626','丘北县','532600',3,'532626000000',5,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3052,'532627','广南县','532600',3,'532627000000',6,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3053,'532628','富宁县','532600',3,'532628000000',7,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3054,'532800','西双版纳傣族自治州','530000',2,'532800000000',11,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3055,'532801','景洪市','532800',3,'532801000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3056,'532822','勐海县','532800',3,'532822000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3057,'532823','勐腊县','532800',3,'532823000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3058,'532900','大理白族自治州','530000',2,'532900000000',12,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3059,'532901','大理市','532900',3,'532901000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3060,'532922','漾濞彝族自治县','532900',3,'532922000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3061,'532923','祥云县','532900',3,'532923000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3062,'532924','宾川县','532900',3,'532924000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3063,'532925','弥渡县','532900',3,'532925000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3064,'532926','南涧彝族自治县','532900',3,'532926000000',5,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3065,'532927','巍山彝族回族自治县','532900',3,'532927000000',6,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3066,'532928','永平县','532900',3,'532928000000',7,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3067,'532929','云龙县','532900',3,'532929000000',8,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3068,'532930','洱源县','532900',3,'532930000000',9,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3069,'532931','剑川县','532900',3,'532931000000',10,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3070,'532932','鹤庆县','532900',3,'532932000000',11,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3071,'533100','德宏傣族景颇族自治州','530000',2,'533100000000',13,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3072,'533102','瑞丽市','533100',3,'533102000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3073,'533103','芒市','533100',3,'533103000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3074,'533122','梁河县','533100',3,'533122000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3075,'533123','盈江县','533100',3,'533123000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3076,'533124','陇川县','533100',3,'533124000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3077,'533300','怒江傈僳族自治州','530000',2,'533300000000',14,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3078,'533301','泸水市','533300',3,'533301000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3079,'533323','福贡县','533300',3,'533323000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3080,'533324','贡山独龙族怒族自治县','533300',3,'533324000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3081,'533325','兰坪白族普米族自治县','533300',3,'533325000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3082,'533400','迪庆藏族自治州','530000',2,'533400000000',15,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3083,'533401','香格里拉市','533400',3,'533401000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3084,'533422','德钦县','533400',3,'533422000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3085,'533423','维西傈僳族自治县','533400',3,'533423000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3086,'540000','西藏自治区','0',1,'540000000000',25,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3087,'540100','拉萨市','540000',2,'540100000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3088,'540101','市辖区','540100',3,'540101000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3089,'540102','城关区','540100',3,'540102000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3090,'540103','堆龙德庆区','540100',3,'540103000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3091,'540104','达孜区','540100',3,'540104000000',3,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3092,'540121','林周县','540100',3,'540121000000',4,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3093,'540122','当雄县','540100',3,'540122000000',5,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3094,'540123','尼木县','540100',3,'540123000000',6,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3095,'540124','曲水县','540100',3,'540124000000',7,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3096,'540127','墨竹工卡县','540100',3,'540127000000',8,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3097,'540171','格尔木藏青工业园区','540100',3,'540171000000',9,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3098,'540172','拉萨经济技术开发区','540100',3,'540172000000',10,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3099,'540173','西藏文化旅游创意园区','540100',3,'540173000000',11,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3100,'540174','达孜工业园区','540100',3,'540174000000',12,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3101,'540200','日喀则市','540000',2,'540200000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3102,'540202','桑珠孜区','540200',3,'540202000000',0,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3103,'540221','南木林县','540200',3,'540221000000',1,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3104,'540222','江孜县','540200',3,'540222000000',2,0,0,1,'2024-01-23 14:23:57',NULL,NULL,NULL),(3105,'540223','定日县','540200',3,'540223000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3106,'540224','萨迦县','540200',3,'540224000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3107,'540225','拉孜县','540200',3,'540225000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3108,'540226','昂仁县','540200',3,'540226000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3109,'540227','谢通门县','540200',3,'540227000000',7,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3110,'540228','白朗县','540200',3,'540228000000',8,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3111,'540229','仁布县','540200',3,'540229000000',9,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3112,'540230','康马县','540200',3,'540230000000',10,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3113,'540231','定结县','540200',3,'540231000000',11,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3114,'540232','仲巴县','540200',3,'540232000000',12,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3115,'540233','亚东县','540200',3,'540233000000',13,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3116,'540234','吉隆县','540200',3,'540234000000',14,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3117,'540235','聂拉木县','540200',3,'540235000000',15,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3118,'540236','萨嘎县','540200',3,'540236000000',16,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3119,'540237','岗巴县','540200',3,'540237000000',17,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3120,'540300','昌都市','540000',2,'540300000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3121,'540302','卡若区','540300',3,'540302000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3122,'540321','江达县','540300',3,'540321000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3123,'540322','贡觉县','540300',3,'540322000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3124,'540323','类乌齐县','540300',3,'540323000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3125,'540324','丁青县','540300',3,'540324000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3126,'540325','察雅县','540300',3,'540325000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3127,'540326','八宿县','540300',3,'540326000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3128,'540327','左贡县','540300',3,'540327000000',7,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3129,'540328','芒康县','540300',3,'540328000000',8,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3130,'540329','洛隆县','540300',3,'540329000000',9,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3131,'540330','边坝县','540300',3,'540330000000',10,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3132,'540400','林芝市','540000',2,'540400000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3133,'540402','巴宜区','540400',3,'540402000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3134,'540421','工布江达县','540400',3,'540421000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3135,'540423','墨脱县','540400',3,'540423000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3136,'540424','波密县','540400',3,'540424000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3137,'540425','察隅县','540400',3,'540425000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3138,'540426','朗县','540400',3,'540426000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3139,'540481','米林市','540400',3,'540481000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3140,'540500','山南市','540000',2,'540500000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3141,'540501','市辖区','540500',3,'540501000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3142,'540502','乃东区','540500',3,'540502000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3143,'540521','扎囊县','540500',3,'540521000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3144,'540522','贡嘎县','540500',3,'540522000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3145,'540523','桑日县','540500',3,'540523000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3146,'540524','琼结县','540500',3,'540524000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3147,'540525','曲松县','540500',3,'540525000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3148,'540526','措美县','540500',3,'540526000000',7,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3149,'540527','洛扎县','540500',3,'540527000000',8,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3150,'540528','加查县','540500',3,'540528000000',9,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3151,'540529','隆子县','540500',3,'540529000000',10,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3152,'540531','浪卡子县','540500',3,'540531000000',11,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3153,'540581','错那市','540500',3,'540581000000',12,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3154,'540600','那曲市','540000',2,'540600000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3155,'540602','色尼区','540600',3,'540602000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3156,'540621','嘉黎县','540600',3,'540621000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3157,'540622','比如县','540600',3,'540622000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3158,'540623','聂荣县','540600',3,'540623000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3159,'540624','安多县','540600',3,'540624000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3160,'540625','申扎县','540600',3,'540625000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3161,'540626','索县','540600',3,'540626000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3162,'540627','班戈县','540600',3,'540627000000',7,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3163,'540628','巴青县','540600',3,'540628000000',8,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3164,'540629','尼玛县','540600',3,'540629000000',9,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3165,'540630','双湖县','540600',3,'540630000000',10,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3166,'542500','阿里地区','540000',2,'542500000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3167,'542521','普兰县','542500',3,'542521000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3168,'542522','札达县','542500',3,'542522000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3169,'542523','噶尔县','542500',3,'542523000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3170,'542524','日土县','542500',3,'542524000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3171,'542525','革吉县','542500',3,'542525000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3172,'542526','改则县','542500',3,'542526000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3173,'542527','措勤县','542500',3,'542527000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3174,'610000','陕西省','0',1,'610000000000',26,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3175,'610100','西安市','610000',2,'610100000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3176,'610101','市辖区','610100',3,'610101000000',0,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3177,'610102','新城区','610100',3,'610102000000',1,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3178,'610103','碑林区','610100',3,'610103000000',2,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3179,'610104','莲湖区','610100',3,'610104000000',3,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3180,'610111','灞桥区','610100',3,'610111000000',4,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3181,'610112','未央区','610100',3,'610112000000',5,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3182,'610113','雁塔区','610100',3,'610113000000',6,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3183,'610114','阎良区','610100',3,'610114000000',7,0,0,1,'2024-01-23 14:23:58',NULL,NULL,NULL),(3184,'610115','临潼区','610100',3,'610115000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3185,'610116','长安区','610100',3,'610116000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3186,'610117','高陵区','610100',3,'610117000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3187,'610118','鄠邑区','610100',3,'610118000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3188,'610122','蓝田县','610100',3,'610122000000',12,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3189,'610124','周至县','610100',3,'610124000000',13,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3190,'610200','铜川市','610000',2,'610200000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3191,'610201','市辖区','610200',3,'610201000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3192,'610202','王益区','610200',3,'610202000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3193,'610203','印台区','610200',3,'610203000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3194,'610204','耀州区','610200',3,'610204000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3195,'610222','宜君县','610200',3,'610222000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3196,'610300','宝鸡市','610000',2,'610300000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3197,'610301','市辖区','610300',3,'610301000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3198,'610302','渭滨区','610300',3,'610302000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3199,'610303','金台区','610300',3,'610303000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3200,'610304','陈仓区','610300',3,'610304000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3201,'610305','凤翔区','610300',3,'610305000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3202,'610323','岐山县','610300',3,'610323000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3203,'610324','扶风县','610300',3,'610324000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3204,'610326','眉县','610300',3,'610326000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3205,'610327','陇县','610300',3,'610327000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3206,'610328','千阳县','610300',3,'610328000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3207,'610329','麟游县','610300',3,'610329000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3208,'610330','凤县','610300',3,'610330000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3209,'610331','太白县','610300',3,'610331000000',12,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3210,'610400','咸阳市','610000',2,'610400000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3211,'610401','市辖区','610400',3,'610401000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3212,'610402','秦都区','610400',3,'610402000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3213,'610403','杨陵区','610400',3,'610403000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3214,'610404','渭城区','610400',3,'610404000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3215,'610422','三原县','610400',3,'610422000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3216,'610423','泾阳县','610400',3,'610423000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3217,'610424','乾县','610400',3,'610424000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3218,'610425','礼泉县','610400',3,'610425000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3219,'610426','永寿县','610400',3,'610426000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3220,'610428','长武县','610400',3,'610428000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3221,'610429','旬邑县','610400',3,'610429000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3222,'610430','淳化县','610400',3,'610430000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3223,'610431','武功县','610400',3,'610431000000',12,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3224,'610481','兴平市','610400',3,'610481000000',13,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3225,'610482','彬州市','610400',3,'610482000000',14,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3226,'610500','渭南市','610000',2,'610500000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3227,'610501','市辖区','610500',3,'610501000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3228,'610502','临渭区','610500',3,'610502000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3229,'610503','华州区','610500',3,'610503000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3230,'610522','潼关县','610500',3,'610522000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3231,'610523','大荔县','610500',3,'610523000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3232,'610524','合阳县','610500',3,'610524000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3233,'610525','澄城县','610500',3,'610525000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3234,'610526','蒲城县','610500',3,'610526000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3235,'610527','白水县','610500',3,'610527000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3236,'610528','富平县','610500',3,'610528000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3237,'610581','韩城市','610500',3,'610581000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3238,'610582','华阴市','610500',3,'610582000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3239,'610600','延安市','610000',2,'610600000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3240,'610601','市辖区','610600',3,'610601000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3241,'610602','宝塔区','610600',3,'610602000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3242,'610603','安塞区','610600',3,'610603000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3243,'610621','延长县','610600',3,'610621000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3244,'610622','延川县','610600',3,'610622000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3245,'610625','志丹县','610600',3,'610625000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3246,'610626','吴起县','610600',3,'610626000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3247,'610627','甘泉县','610600',3,'610627000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3248,'610628','富县','610600',3,'610628000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3249,'610629','洛川县','610600',3,'610629000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3250,'610630','宜川县','610600',3,'610630000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3251,'610631','黄龙县','610600',3,'610631000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3252,'610632','黄陵县','610600',3,'610632000000',12,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3253,'610681','子长市','610600',3,'610681000000',13,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3254,'610700','汉中市','610000',2,'610700000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3255,'610701','市辖区','610700',3,'610701000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3256,'610702','汉台区','610700',3,'610702000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3257,'610703','南郑区','610700',3,'610703000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3258,'610722','城固县','610700',3,'610722000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3259,'610723','洋县','610700',3,'610723000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3260,'610724','西乡县','610700',3,'610724000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3261,'610725','勉县','610700',3,'610725000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3262,'610726','宁强县','610700',3,'610726000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3263,'610727','略阳县','610700',3,'610727000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3264,'610728','镇巴县','610700',3,'610728000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3265,'610729','留坝县','610700',3,'610729000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3266,'610730','佛坪县','610700',3,'610730000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3267,'610800','榆林市','610000',2,'610800000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3268,'610801','市辖区','610800',3,'610801000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3269,'610802','榆阳区','610800',3,'610802000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3270,'610803','横山区','610800',3,'610803000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3271,'610822','府谷县','610800',3,'610822000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3272,'610824','靖边县','610800',3,'610824000000',4,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3273,'610825','定边县','610800',3,'610825000000',5,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3274,'610826','绥德县','610800',3,'610826000000',6,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3275,'610827','米脂县','610800',3,'610827000000',7,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3276,'610828','佳县','610800',3,'610828000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3277,'610829','吴堡县','610800',3,'610829000000',9,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3278,'610830','清涧县','610800',3,'610830000000',10,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3279,'610831','子洲县','610800',3,'610831000000',11,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3280,'610881','神木市','610800',3,'610881000000',12,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3281,'610900','安康市','610000',2,'610900000000',8,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3282,'610901','市辖区','610900',3,'610901000000',0,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3283,'610902','汉滨区','610900',3,'610902000000',1,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3284,'610921','汉阴县','610900',3,'610921000000',2,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3285,'610922','石泉县','610900',3,'610922000000',3,0,0,1,'2024-01-23 14:23:59',NULL,NULL,NULL),(3286,'610923','宁陕县','610900',3,'610923000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3287,'610924','紫阳县','610900',3,'610924000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3288,'610925','岚皋县','610900',3,'610925000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3289,'610926','平利县','610900',3,'610926000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3290,'610927','镇坪县','610900',3,'610927000000',8,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3291,'610929','白河县','610900',3,'610929000000',9,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3292,'610981','旬阳市','610900',3,'610981000000',10,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3293,'611000','商洛市','610000',2,'611000000000',9,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3294,'611001','市辖区','611000',3,'611001000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3295,'611002','商州区','611000',3,'611002000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3296,'611021','洛南县','611000',3,'611021000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3297,'611022','丹凤县','611000',3,'611022000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3298,'611023','商南县','611000',3,'611023000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3299,'611024','山阳县','611000',3,'611024000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3300,'611025','镇安县','611000',3,'611025000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3301,'611026','柞水县','611000',3,'611026000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3302,'620000','甘肃省','0',1,'620000000000',27,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3303,'620100','兰州市','620000',2,'620100000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3304,'620101','市辖区','620100',3,'620101000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3305,'620102','城关区','620100',3,'620102000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3306,'620103','七里河区','620100',3,'620103000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3307,'620104','西固区','620100',3,'620104000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3308,'620105','安宁区','620100',3,'620105000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3309,'620111','红古区','620100',3,'620111000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3310,'620121','永登县','620100',3,'620121000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3311,'620122','皋兰县','620100',3,'620122000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3312,'620123','榆中县','620100',3,'620123000000',8,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3313,'620171','兰州新区','620100',3,'620171000000',9,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3314,'620200','嘉峪关市','620000',2,'620200000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3315,'620201','市辖区','620200',3,'620201000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3316,'620300','金昌市','620000',2,'620300000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3317,'620301','市辖区','620300',3,'620301000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3318,'620302','金川区','620300',3,'620302000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3319,'620321','永昌县','620300',3,'620321000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3320,'620400','白银市','620000',2,'620400000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3321,'620401','市辖区','620400',3,'620401000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3322,'620402','白银区','620400',3,'620402000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3323,'620403','平川区','620400',3,'620403000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3324,'620421','靖远县','620400',3,'620421000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3325,'620422','会宁县','620400',3,'620422000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3326,'620423','景泰县','620400',3,'620423000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3327,'620500','天水市','620000',2,'620500000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3328,'620501','市辖区','620500',3,'620501000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3329,'620502','秦州区','620500',3,'620502000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3330,'620503','麦积区','620500',3,'620503000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3331,'620521','清水县','620500',3,'620521000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3332,'620522','秦安县','620500',3,'620522000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3333,'620523','甘谷县','620500',3,'620523000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3334,'620524','武山县','620500',3,'620524000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3335,'620525','张家川回族自治县','620500',3,'620525000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3336,'620600','武威市','620000',2,'620600000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3337,'620601','市辖区','620600',3,'620601000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3338,'620602','凉州区','620600',3,'620602000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3339,'620621','民勤县','620600',3,'620621000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3340,'620622','古浪县','620600',3,'620622000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3341,'620623','天祝藏族自治县','620600',3,'620623000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3342,'620700','张掖市','620000',2,'620700000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3343,'620701','市辖区','620700',3,'620701000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3344,'620702','甘州区','620700',3,'620702000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3345,'620721','肃南裕固族自治县','620700',3,'620721000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3346,'620722','民乐县','620700',3,'620722000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3347,'620723','临泽县','620700',3,'620723000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3348,'620724','高台县','620700',3,'620724000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3349,'620725','山丹县','620700',3,'620725000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3350,'620800','平凉市','620000',2,'620800000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3351,'620801','市辖区','620800',3,'620801000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3352,'620802','崆峒区','620800',3,'620802000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3353,'620821','泾川县','620800',3,'620821000000',2,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3354,'620822','灵台县','620800',3,'620822000000',3,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3355,'620823','崇信县','620800',3,'620823000000',4,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3356,'620825','庄浪县','620800',3,'620825000000',5,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3357,'620826','静宁县','620800',3,'620826000000',6,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3358,'620881','华亭市','620800',3,'620881000000',7,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3359,'620900','酒泉市','620000',2,'620900000000',8,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3360,'620901','市辖区','620900',3,'620901000000',0,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3361,'620902','肃州区','620900',3,'620902000000',1,0,0,1,'2024-01-23 14:24:00',NULL,NULL,NULL),(3362,'620921','金塔县','620900',3,'620921000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3363,'620922','瓜州县','620900',3,'620922000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3364,'620923','肃北蒙古族自治县','620900',3,'620923000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3365,'620924','阿克塞哈萨克族自治县','620900',3,'620924000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3366,'620981','玉门市','620900',3,'620981000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3367,'620982','敦煌市','620900',3,'620982000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3368,'621000','庆阳市','620000',2,'621000000000',9,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3369,'621001','市辖区','621000',3,'621001000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3370,'621002','西峰区','621000',3,'621002000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3371,'621021','庆城县','621000',3,'621021000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3372,'621022','环县','621000',3,'621022000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3373,'621023','华池县','621000',3,'621023000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3374,'621024','合水县','621000',3,'621024000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3375,'621025','正宁县','621000',3,'621025000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3376,'621026','宁县','621000',3,'621026000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3377,'621027','镇原县','621000',3,'621027000000',8,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3378,'621100','定西市','620000',2,'621100000000',10,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3379,'621101','市辖区','621100',3,'621101000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3380,'621102','安定区','621100',3,'621102000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3381,'621121','通渭县','621100',3,'621121000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3382,'621122','陇西县','621100',3,'621122000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3383,'621123','渭源县','621100',3,'621123000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3384,'621124','临洮县','621100',3,'621124000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3385,'621125','漳县','621100',3,'621125000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3386,'621126','岷县','621100',3,'621126000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3387,'621200','陇南市','620000',2,'621200000000',11,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3388,'621201','市辖区','621200',3,'621201000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3389,'621202','武都区','621200',3,'621202000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3390,'621221','成县','621200',3,'621221000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3391,'621222','文县','621200',3,'621222000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3392,'621223','宕昌县','621200',3,'621223000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3393,'621224','康县','621200',3,'621224000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3394,'621225','西和县','621200',3,'621225000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3395,'621226','礼县','621200',3,'621226000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3396,'621227','徽县','621200',3,'621227000000',8,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3397,'621228','两当县','621200',3,'621228000000',9,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3398,'622900','临夏回族自治州','620000',2,'622900000000',12,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3399,'622901','临夏市','622900',3,'622901000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3400,'622921','临夏县','622900',3,'622921000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3401,'622922','康乐县','622900',3,'622922000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3402,'622923','永靖县','622900',3,'622923000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3403,'622924','广河县','622900',3,'622924000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3404,'622925','和政县','622900',3,'622925000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3405,'622926','东乡族自治县','622900',3,'622926000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3406,'622927','积石山保安族东乡族撒拉族自治县','622900',3,'622927000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3407,'623000','甘南藏族自治州','620000',2,'623000000000',13,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3408,'623001','合作市','623000',3,'623001000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3409,'623021','临潭县','623000',3,'623021000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3410,'623022','卓尼县','623000',3,'623022000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3411,'623023','舟曲县','623000',3,'623023000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3412,'623024','迭部县','623000',3,'623024000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3413,'623025','玛曲县','623000',3,'623025000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3414,'623026','碌曲县','623000',3,'623026000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3415,'623027','夏河县','623000',3,'623027000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3416,'630000','青海省','0',1,'630000000000',28,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3417,'630100','西宁市','630000',2,'630100000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3418,'630101','市辖区','630100',3,'630101000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3419,'630102','城东区','630100',3,'630102000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3420,'630103','城中区','630100',3,'630103000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3421,'630104','城西区','630100',3,'630104000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3422,'630105','城北区','630100',3,'630105000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3423,'630106','湟中区','630100',3,'630106000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3424,'630121','大通回族土族自治县','630100',3,'630121000000',6,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3425,'630123','湟源县','630100',3,'630123000000',7,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3426,'630200','海东市','630000',2,'630200000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3427,'630202','乐都区','630200',3,'630202000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3428,'630203','平安区','630200',3,'630203000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3429,'630222','民和回族土族自治县','630200',3,'630222000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3430,'630223','互助土族自治县','630200',3,'630223000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3431,'630224','化隆回族自治县','630200',3,'630224000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3432,'630225','循化撒拉族自治县','630200',3,'630225000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3433,'632200','海北藏族自治州','630000',2,'632200000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3434,'632221','门源回族自治县','632200',3,'632221000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3435,'632222','祁连县','632200',3,'632222000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3436,'632223','海晏县','632200',3,'632223000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3437,'632224','刚察县','632200',3,'632224000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3438,'632300','黄南藏族自治州','630000',2,'632300000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3439,'632301','同仁市','632300',3,'632301000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3440,'632322','尖扎县','632300',3,'632322000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3441,'632323','泽库县','632300',3,'632323000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3442,'632324','河南蒙古族自治县','632300',3,'632324000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3443,'632500','海南藏族自治州','630000',2,'632500000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3444,'632521','共和县','632500',3,'632521000000',0,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3445,'632522','同德县','632500',3,'632522000000',1,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3446,'632523','贵德县','632500',3,'632523000000',2,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3447,'632524','兴海县','632500',3,'632524000000',3,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3448,'632525','贵南县','632500',3,'632525000000',4,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3449,'632600','果洛藏族自治州','630000',2,'632600000000',5,0,0,1,'2024-01-23 14:24:01',NULL,NULL,NULL),(3450,'632621','玛沁县','632600',3,'632621000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3451,'632622','班玛县','632600',3,'632622000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3452,'632623','甘德县','632600',3,'632623000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3453,'632624','达日县','632600',3,'632624000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3454,'632625','久治县','632600',3,'632625000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3455,'632626','玛多县','632600',3,'632626000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3456,'632700','玉树藏族自治州','630000',2,'632700000000',6,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3457,'632701','玉树市','632700',3,'632701000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3458,'632722','杂多县','632700',3,'632722000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3459,'632723','称多县','632700',3,'632723000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3460,'632724','治多县','632700',3,'632724000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3461,'632725','囊谦县','632700',3,'632725000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3462,'632726','曲麻莱县','632700',3,'632726000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3463,'632800','海西蒙古族藏族自治州','630000',2,'632800000000',7,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3464,'632801','格尔木市','632800',3,'632801000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3465,'632802','德令哈市','632800',3,'632802000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3466,'632803','茫崖市','632800',3,'632803000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3467,'632821','乌兰县','632800',3,'632821000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3468,'632822','都兰县','632800',3,'632822000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3469,'632823','天峻县','632800',3,'632823000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3470,'632857','大柴旦行政委员会','632800',3,'632857000000',6,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3471,'640000','宁夏回族自治区','0',1,'640000000000',29,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3472,'640100','银川市','640000',2,'640100000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3473,'640101','市辖区','640100',3,'640101000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3474,'640104','兴庆区','640100',3,'640104000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3475,'640105','西夏区','640100',3,'640105000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3476,'640106','金凤区','640100',3,'640106000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3477,'640121','永宁县','640100',3,'640121000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3478,'640122','贺兰县','640100',3,'640122000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3479,'640181','灵武市','640100',3,'640181000000',6,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3480,'640200','石嘴山市','640000',2,'640200000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3481,'640201','市辖区','640200',3,'640201000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3482,'640202','大武口区','640200',3,'640202000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3483,'640205','惠农区','640200',3,'640205000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3484,'640221','平罗县','640200',3,'640221000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3485,'640300','吴忠市','640000',2,'640300000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3486,'640301','市辖区','640300',3,'640301000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3487,'640302','利通区','640300',3,'640302000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3488,'640303','红寺堡区','640300',3,'640303000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3489,'640323','盐池县','640300',3,'640323000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3490,'640324','同心县','640300',3,'640324000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3491,'640381','青铜峡市','640300',3,'640381000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3492,'640400','固原市','640000',2,'640400000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3493,'640401','市辖区','640400',3,'640401000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3494,'640402','原州区','640400',3,'640402000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3495,'640422','西吉县','640400',3,'640422000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3496,'640423','隆德县','640400',3,'640423000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3497,'640424','泾源县','640400',3,'640424000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3498,'640425','彭阳县','640400',3,'640425000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3499,'640500','中卫市','640000',2,'640500000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3500,'640501','市辖区','640500',3,'640501000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3501,'640502','沙坡头区','640500',3,'640502000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3502,'640521','中宁县','640500',3,'640521000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3503,'640522','海原县','640500',3,'640522000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3504,'650000','新疆维吾尔自治区','0',1,'650000000000',30,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3505,'650100','乌鲁木齐市','650000',2,'650100000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3506,'650101','市辖区','650100',3,'650101000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3507,'650102','天山区','650100',3,'650102000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3508,'650103','沙依巴克区','650100',3,'650103000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3509,'650104','新市区','650100',3,'650104000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3510,'650105','水磨沟区','650100',3,'650105000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3511,'650106','头屯河区','650100',3,'650106000000',5,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3512,'650107','达坂城区','650100',3,'650107000000',6,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3513,'650109','米东区','650100',3,'650109000000',7,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3514,'650121','乌鲁木齐县','650100',3,'650121000000',8,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3515,'650200','克拉玛依市','650000',2,'650200000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3516,'650201','市辖区','650200',3,'650201000000',0,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3517,'650202','独山子区','650200',3,'650202000000',1,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3518,'650203','克拉玛依区','650200',3,'650203000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3519,'650204','白碱滩区','650200',3,'650204000000',3,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3520,'650205','乌尔禾区','650200',3,'650205000000',4,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3521,'650400','吐鲁番市','650000',2,'650400000000',2,0,0,1,'2024-01-23 14:24:02',NULL,NULL,NULL),(3522,'650402','高昌区','650400',3,'650402000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3523,'650421','鄯善县','650400',3,'650421000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3524,'650422','托克逊县','650400',3,'650422000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3525,'650500','哈密市','650000',2,'650500000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3526,'650502','伊州区','650500',3,'650502000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3527,'650521','巴里坤哈萨克自治县','650500',3,'650521000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3528,'650522','伊吾县','650500',3,'650522000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3529,'652300','昌吉回族自治州','650000',2,'652300000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3530,'652301','昌吉市','652300',3,'652301000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3531,'652302','阜康市','652300',3,'652302000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3532,'652323','呼图壁县','652300',3,'652323000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3533,'652324','玛纳斯县','652300',3,'652324000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3534,'652325','奇台县','652300',3,'652325000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3535,'652327','吉木萨尔县','652300',3,'652327000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3536,'652328','木垒哈萨克自治县','652300',3,'652328000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3537,'652700','博尔塔拉蒙古自治州','650000',2,'652700000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3538,'652701','博乐市','652700',3,'652701000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3539,'652702','阿拉山口市','652700',3,'652702000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3540,'652722','精河县','652700',3,'652722000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3541,'652723','温泉县','652700',3,'652723000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3542,'652800','巴音郭楞蒙古自治州','650000',2,'652800000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3543,'652801','库尔勒市','652800',3,'652801000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3544,'652822','轮台县','652800',3,'652822000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3545,'652823','尉犁县','652800',3,'652823000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3546,'652824','若羌县','652800',3,'652824000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3547,'652825','且末县','652800',3,'652825000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3548,'652826','焉耆回族自治县','652800',3,'652826000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3549,'652827','和静县','652800',3,'652827000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3550,'652828','和硕县','652800',3,'652828000000',7,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3551,'652829','博湖县','652800',3,'652829000000',8,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3552,'652900','阿克苏地区','650000',2,'652900000000',7,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3553,'652901','阿克苏市','652900',3,'652901000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3554,'652902','库车市','652900',3,'652902000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3555,'652922','温宿县','652900',3,'652922000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3556,'652924','沙雅县','652900',3,'652924000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3557,'652925','新和县','652900',3,'652925000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3558,'652926','拜城县','652900',3,'652926000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3559,'652927','乌什县','652900',3,'652927000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3560,'652928','阿瓦提县','652900',3,'652928000000',7,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3561,'652929','柯坪县','652900',3,'652929000000',8,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3562,'653000','克孜勒苏柯尔克孜自治州','650000',2,'653000000000',8,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3563,'653001','阿图什市','653000',3,'653001000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3564,'653022','阿克陶县','653000',3,'653022000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3565,'653023','阿合奇县','653000',3,'653023000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3566,'653024','乌恰县','653000',3,'653024000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3567,'653100','喀什地区','650000',2,'653100000000',9,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3568,'653101','喀什市','653100',3,'653101000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3569,'653121','疏附县','653100',3,'653121000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3570,'653122','疏勒县','653100',3,'653122000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3571,'653123','英吉沙县','653100',3,'653123000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3572,'653124','泽普县','653100',3,'653124000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3573,'653125','莎车县','653100',3,'653125000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3574,'653126','叶城县','653100',3,'653126000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3575,'653127','麦盖提县','653100',3,'653127000000',7,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3576,'653128','岳普湖县','653100',3,'653128000000',8,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3577,'653129','伽师县','653100',3,'653129000000',9,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3578,'653130','巴楚县','653100',3,'653130000000',10,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3579,'653131','塔什库尔干塔吉克自治县','653100',3,'653131000000',11,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3580,'653200','和田地区','650000',2,'653200000000',10,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3581,'653201','和田市','653200',3,'653201000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3582,'653221','和田县','653200',3,'653221000000',1,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3583,'653222','墨玉县','653200',3,'653222000000',2,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3584,'653223','皮山县','653200',3,'653223000000',3,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3585,'653224','洛浦县','653200',3,'653224000000',4,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3586,'653225','策勒县','653200',3,'653225000000',5,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3587,'653226','于田县','653200',3,'653226000000',6,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3588,'653227','民丰县','653200',3,'653227000000',7,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3589,'654000','伊犁哈萨克自治州','650000',2,'654000000000',11,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3590,'654002','伊宁市','654000',3,'654002000000',0,0,0,1,'2024-01-23 14:24:03',NULL,NULL,NULL),(3591,'654003','奎屯市','654000',3,'654003000000',1,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3592,'654004','霍尔果斯市','654000',3,'654004000000',2,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3593,'654021','伊宁县','654000',3,'654021000000',3,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3594,'654022','察布查尔锡伯自治县','654000',3,'654022000000',4,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3595,'654023','霍城县','654000',3,'654023000000',5,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3596,'654024','巩留县','654000',3,'654024000000',6,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3597,'654025','新源县','654000',3,'654025000000',7,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3598,'654026','昭苏县','654000',3,'654026000000',8,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3599,'654027','特克斯县','654000',3,'654027000000',9,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3600,'654028','尼勒克县','654000',3,'654028000000',10,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3601,'654200','塔城地区','650000',2,'654200000000',12,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3602,'654201','塔城市','654200',3,'654201000000',0,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3603,'654202','乌苏市','654200',3,'654202000000',1,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3604,'654203','沙湾市','654200',3,'654203000000',2,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3605,'654221','额敏县','654200',3,'654221000000',3,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3606,'654224','托里县','654200',3,'654224000000',4,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3607,'654225','裕民县','654200',3,'654225000000',5,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3608,'654226','和布克赛尔蒙古自治县','654200',3,'654226000000',6,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3609,'654300','阿勒泰地区','650000',2,'654300000000',13,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3610,'654301','阿勒泰市','654300',3,'654301000000',0,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3611,'654321','布尔津县','654300',3,'654321000000',1,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3612,'654322','富蕴县','654300',3,'654322000000',2,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3613,'654323','福海县','654300',3,'654323000000',3,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3614,'654324','哈巴河县','654300',3,'654324000000',4,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3615,'654325','青河县','654300',3,'654325000000',5,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3616,'654326','吉木乃县','654300',3,'654326000000',6,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3617,'659000','自治区直辖县级行政区划','650000',2,'659000000000',14,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3618,'659001','石河子市','659000',3,'659001000000',0,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3619,'659002','阿拉尔市','659000',3,'659002000000',1,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3620,'659003','图木舒克市','659000',3,'659003000000',2,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3621,'659004','五家渠市','659000',3,'659004000000',3,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3622,'659005','北屯市','659000',3,'659005000000',4,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3623,'659006','铁门关市','659000',3,'659006000000',5,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3624,'659007','双河市','659000',3,'659007000000',6,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3625,'659008','可克达拉市','659000',3,'659008000000',7,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3626,'659009','昆玉市','659000',3,'659009000000',8,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3627,'659010','胡杨河市','659000',3,'659010000000',9,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3628,'659011','新星市','659000',3,'659011000000',10,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3629,'659012','白杨市','659000',3,'659012000000',11,0,0,1,'2024-01-23 14:24:04',NULL,NULL,NULL),(3630,'441901','市辖区','441900',2,'441901000000',1,0,0,1,'2025-03-10 15:06:08',NULL,NULL,NULL),(3631,'442001','市辖区','442000',2,'442001000000',1,0,0,1,'2025-03-10 15:06:08',NULL,NULL,NULL);
/*!40000 ALTER TABLE `sys_area` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_client_auth_attempt`
--

LOCK TABLES `sys_client_auth_attempt` WRITE;
/*!40000 ALTER TABLE `sys_client_auth_attempt` DISABLE KEYS */;
INSERT INTO `sys_client_auth_attempt` VALUES (2110252334733893633,'master','master','K2Cl7YZm2vFMGv-h0OgM6c9Q2X10J6wMTdaNxuJeuz4','USERNAME_HASH','RESOURCE_OWNER_CREDENTIAL',1,'2026-10-14 14:12:18'),(2110252349543981058,'master','master','master','CLIENT_ID','CLIENT_AUTH',1,'2026-10-14 14:12:21');
/*!40000 ALTER TABLE `sys_client_auth_attempt` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_datasource_config`
--

LOCK TABLES `sys_datasource_config` WRITE;
/*!40000 ALTER TABLE `sys_datasource_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_datasource_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_dict`
--

LOCK TABLES `sys_dict` WRITE;
/*!40000 ALTER TABLE `sys_dict` DISABLE KEYS */;
INSERT INTO `sys_dict` VALUES (1,'system','area_level',NULL,'country','国家','country',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(2,'system','area_level',NULL,'province','省份/直辖市','province',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(3,'system','area_level',NULL,'city','地市','city',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(4,'system','area_level',NULL,'district','区县','district',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(5,'system','fieldType',NULL,'TXT',' 文本','TXT',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(6,'system','fieldType',NULL,'NUM','数字','NUM',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(7,'system','fieldType',NULL,'MONEY','金额','MONEY',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(8,'system','fieldType',NULL,'FLOAT','浮点数','FLOAT',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(9,'system','fieldType',NULL,'DATE','日期','DATE',NULL,NULL,5,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(10,'system','fieldType',NULL,'DATE_TIME','时间','DATE_TIME',NULL,NULL,6,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(11,'system','fieldType',NULL,'JSON','Json对象','JSON',NULL,NULL,7,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(12,'system','fieldType',NULL,'JSON_LIST','Json数组','JSON_LIST',NULL,NULL,8,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(13,'system','area_level',NULL,'towns','乡镇','towns',NULL,NULL,5,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-22 09:39:14',NULL),(14,'system','grantType',NULL,'authorization_code','授权码模式','authorization_code',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(15,'system','grantType',NULL,'implicit','简化模式','implicit',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-05-10 17:39:05',1248084109452902400),(16,'system','grantType',NULL,'refresh_token','刷新token模式','refresh_token',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-05-10 17:39:18',1248084109452902400),(17,'system','grantType',NULL,'client_credentials','客户端模式','client_credentials',NULL,NULL,5,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-05-10 17:39:50',1248084109452902400),(18,'system','grantType',NULL,'password','密码模式','password',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-05-10 17:39:35',1248084109452902400),(19,'system','applicationType',NULL,'server','服务端应用','server',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(20,'system','applicationType',NULL,'pc','PC网页应用','pc',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(21,'system','applicationType',NULL,'app','手机应用','app',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(22,'system','applicationType',NULL,'wap','手机网页应用','wap',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(23,'system','enterpriseType',NULL,'construction_enterprise','施工企业','1',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(24,'system','enterpriseType',NULL,'build_enterprise','建设企业','2',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(25,'system','templateType',NULL,'user','用户','user',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(26,'system','templateType',NULL,'role','角色','role',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(27,'system','templateType',NULL,'menu','菜单','menu',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(28,'system','templateType',NULL,'organization','组织','organization',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(29,'system','templateType',NULL,'station','岗位','station',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(30,'system','organizationType',NULL,'proprietor_unit','业主单位','proprietor_unit',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(31,'system','organizationType',NULL,'supervision_organization','纪委监察单位','supervision_organization',NULL,NULL,7,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-20 01:08:16',1248084109452902400),(32,'system','organizationType',NULL,'industry_competent_unit','行业主管单位','industry_competent_unit',NULL,NULL,5,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-19 10:45:04',1248084109452902400),(33,'system','organizationType',NULL,'trading_center','交易监管单位','trading_center',NULL,NULL,6,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-19 10:55:25',1248084109452902400),(34,'system','organizationType',NULL,'proprietor_manage_unit','业主管理部门','proprietor_manage_unit',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-19 19:20:31',1248084109452902400),(35,'system','organizationType',NULL,'contracting_natural_person','自然人','contracting_natural_person',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-19 10:44:55',1248084109452902400),(36,'system','organizationType',NULL,'enterprise','企业','enterprise',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-09-19 10:44:46',1248084109452902400),(37,'system','organizationType',NULL,'engineering_personnel','工程人员','engineering_personnel',NULL,NULL,8,1,0,'2024-10-26 14:53:09',1248084109452902400,'2024-10-26 14:59:15',1248084109452902400),(38,'system','enterpriseApplyResult',NULL,'authing','认证中','1',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(39,'system','enterpriseApplyResult',NULL,'auth_success','认证成功','2',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(40,'system','enterpriseApplyResult',NULL,'auth_fail','认证失败','3',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-07-29 14:42:42',1248084109452902400),(41,'system','roleType',NULL,'system_role','系统角色','system_role',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(42,'system','roleType',NULL,'master_role','平台管理角色','master_role',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(43,'system','userType',NULL,'master','管理用户','master',NULL,NULL,1,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(44,'system','userType',NULL,'system','系统用户','system',NULL,NULL,2,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(45,'system','userType',NULL,'enterprise','企业用户','enterprise',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(46,'system','userType',NULL,'third_party','三方用户','third_party',NULL,NULL,4,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(47,'system','roleType',NULL,'approval_role','审批角色','approval_role',NULL,NULL,3,1,0,'2024-04-17 11:09:00',1695984245211742209,'2024-04-17 11:09:00',1695984245211742209),(48,'system','protocol',NULL,'oidc','OIDC','oidc',NULL,NULL,1,1,0,'2024-05-10 14:32:08',1248084109452902400,'2024-05-10 14:32:08',1248084109452902400),(49,'system','protocol',NULL,'oauth','OAuth 2.0','oauth',NULL,NULL,2,1,0,'2024-05-10 14:32:46',1248084109452902400,'2024-05-10 15:26:29',1248084109452902400),(50,'system','protocol',NULL,'cas','CAS','cas',NULL,NULL,4,1,0,'2024-05-10 14:34:19',1248084109452902400,'2024-05-10 15:26:36',1248084109452902400),(51,'system','protocol',NULL,'saml','SAML 2.0','saml',NULL,NULL,3,1,0,'2024-05-10 14:34:47',1248084109452902400,'2024-05-10 15:26:25',1248084109452902400),(52,'system','responseType',NULL,'code','code','code',NULL,NULL,1,1,0,'2024-05-10 16:20:49',1248084109452902400,'2024-05-10 16:20:49',1248084109452902400),(53,'system','responseType',NULL,'token','token','token',NULL,NULL,2,1,0,'2024-05-10 16:20:57',1248084109452902400,'2024-05-10 16:22:40',1248084109452902400),(54,'system','responseType',NULL,'id_token','id_token','id_token',NULL,NULL,3,1,0,'2024-05-10 16:21:06',1248084109452902400,'2024-05-10 16:22:45',1248084109452902400),(55,'system','responseType',NULL,'id_token_token','id_token token','id_token_token',NULL,NULL,4,1,0,'2024-05-10 16:21:28',1248084109452902400,'2024-05-10 16:26:59',1248084109452902400),(56,'system','responseType',NULL,'code_id_token','code id_token','code_id_token',NULL,NULL,5,1,0,'2024-05-10 16:21:56',1248084109452902400,'2024-05-10 16:26:31',1248084109452902400),(57,'system','responseType',NULL,'code_token','code token','code_token',NULL,NULL,6,1,0,'2024-05-10 16:22:16',1248084109452902400,'2024-05-10 16:26:37',1248084109452902400),(58,'system','responseType',NULL,'code_id_token_token','code id_token token','code_id_token_token',NULL,NULL,7,1,0,'2024-05-10 16:22:34',1248084109452902400,'2024-05-10 16:27:11',1248084109452902400),(59,'system','oauthScopes',NULL,'read','read','read',NULL,NULL,1,1,0,'2024-05-10 17:23:00',1248084109452902400,'2024-05-10 17:23:00',1248084109452902400),(60,'system','oauthScopes',NULL,'write','write','write',NULL,NULL,2,1,0,'2024-05-10 17:23:08',1248084109452902400,'2024-05-10 17:24:03',1248084109452902400),(61,'system','oauthScopes',NULL,'openid','openid','openid',NULL,NULL,3,1,0,'2024-05-10 17:23:25',1248084109452902400,'2024-05-10 17:24:07',1248084109452902400),(62,'system','oauthScopes',NULL,'profile','profile','profile',NULL,NULL,4,1,0,'2024-05-10 17:23:33',1248084109452902400,'2024-05-10 17:24:13',1248084109452902400),(63,'system','oauthScopes',NULL,'email','email','email',NULL,NULL,5,1,0,'2024-05-10 17:23:40',1248084109452902400,'2024-05-10 17:24:17',1248084109452902400),(64,'system','oauthScopes',NULL,'phone','phone','phone',NULL,NULL,6,1,0,'2024-05-10 17:23:49',1248084109452902400,'2024-05-10 17:24:23',1248084109452902400),(65,'system','oauthScopes',NULL,'address','address','address',NULL,NULL,7,1,0,'2024-05-10 17:23:58',1248084109452902400,'2024-05-10 17:24:27',1248084109452902400),(66,'system','grantType',NULL,'sms_code','短信模式','sms_code',NULL,NULL,6,1,0,'2024-05-10 17:37:43',1248084109452902400,'2024-05-14 11:42:06',1248084109452902400),(67,'system','grantType',NULL,'free_login','免密模式','free_login',NULL,NULL,7,1,0,'2024-05-10 17:40:22',1248084109452902400,'2024-05-10 17:40:29',1248084109452902400),(68,'system','grantType',NULL,'ca','CA模式','ca',NULL,NULL,8,1,0,'2024-05-10 17:40:51',1248084109452902400,'2025-10-17 11:19:12',1248084109452902400),(69,'system','scopeType',NULL,'all','全部','all',NULL,NULL,1,1,0,'2024-05-13 09:23:11',1248084109452902400,'2024-05-13 09:55:03',1248084109452902400),(70,'system','scopeType',NULL,'user','用户','user',NULL,NULL,2,1,0,'2024-05-13 09:23:24',1248084109452902400,'2024-05-13 09:55:08',1248084109452902400),(71,'system','scopeType',NULL,'organization','组织','organization',NULL,NULL,3,1,0,'2024-05-13 09:52:28',1248084109452902400,'2024-05-13 09:55:11',1248084109452902400),(72,'system','scopeType',NULL,'role','角色','role',NULL,NULL,4,1,0,'2024-05-13 09:52:56',1248084109452902400,'2024-05-13 09:55:16',1248084109452902400),(73,'system','scopeType',NULL,'menu','菜单','menu',NULL,NULL,5,1,1,'2024-05-13 09:53:15',1248084109452902400,'2024-05-14 08:39:56',1248084109452902400),(74,'system','scopeType',NULL,'enterprise','企业','enterprise',NULL,NULL,5,1,0,'2024-05-13 09:53:48',1248084109452902400,'2024-05-14 08:40:02',1248084109452902400),(75,'system','scopeType',NULL,'station','岗位','station',NULL,NULL,6,1,0,'2024-05-13 09:54:10',1248084109452902400,'2024-05-14 08:40:05',1248084109452902400),(76,'system','platformType',NULL,'gitee','码云','gitee',NULL,NULL,1,1,0,'2024-05-23 15:16:54',1248084109452902400,'2024-05-23 15:16:54',1248084109452902400),(77,'system','platformType',NULL,'dingTalkV2','钉钉','dingTalkV2',NULL,NULL,2,1,0,'2024-05-23 15:17:34',1248084109452902400,'2024-05-23 15:17:40',1248084109452902400),(78,'system','identitySourceType',NULL,'social','社会身份源','social',NULL,NULL,1,1,0,'2024-05-27 09:48:34',1248084109452902400,'2024-05-27 09:48:34',1248084109452902400),(79,'system','identitySourceType',NULL,'enterprise','企业身份源','enterprise',NULL,NULL,2,1,0,'2024-05-27 09:48:50',1248084109452902400,'2024-05-27 09:48:50',1248084109452902400),(80,'system','menuType',NULL,'PC','PC端','PC',NULL,NULL,1,1,0,'2024-05-27 17:12:13',1248084109452902400,'2024-05-27 17:12:13',1248084109452902400),(81,'system','menuType',NULL,'H5','H5端','H5',NULL,NULL,2,1,0,'2024-05-27 17:12:25',1248084109452902400,'2024-05-28 16:19:44',1248084109452902400),(82,'system','positionType',NULL,'left','左侧','left',NULL,NULL,1,1,0,'2024-05-27 17:32:18',1248084109452902400,'2024-05-27 17:32:18',1248084109452902400),(83,'system','positionType',NULL,'top','顶部','top',NULL,NULL,2,1,0,'2024-05-27 17:32:33',1248084109452902400,'2024-05-27 17:32:33',1248084109452902400),(84,'system','positionType',NULL,'right','右侧','right',NULL,NULL,3,1,0,'2024-05-27 17:32:46',1248084109452902400,'2024-05-27 17:32:46',1248084109452902400),(85,'system','positionType',NULL,'bottom','底部','bottom',NULL,NULL,4,1,0,'2024-05-27 17:32:59',1248084109452902400,'2024-05-27 17:32:59',1248084109452902400),(86,'system','registerSource',NULL,'self_registration','系统注册','0',NULL,NULL,1,1,0,'2024-05-29 15:12:54',1248084109452902400,'2024-05-29 15:12:54',1248084109452902400),(87,'system','registerSource',NULL,'pinming','品茗','1',NULL,NULL,2,1,0,'2024-05-29 15:14:43',1248084109452902400,'2024-05-29 15:14:43',1248084109452902400),(88,'system','registerSource',NULL,'glodon','广联达','2',NULL,NULL,3,1,0,'2024-05-29 15:15:20',1248084109452902400,'2024-05-29 15:15:24',1248084109452902400),(89,'system','registerSource',NULL,'transaction_system','交易系统','3',NULL,NULL,4,1,0,'2024-05-29 15:15:20',1248084109452902400,'2024-05-29 15:15:24',1248084109452902400),(1910162375101677570,'system','workOrderType',NULL,'mysql_delete_project','删除项目数据(mysql)','mysql_delete_project',NULL,NULL,2,1,0,'2025-04-10 10:46:14',1695984245211742209,'2025-11-25 14:11:28',1248084109452902400),(1910162614063759362,'system','workOrderType',NULL,'mysql_delete_project_and_initiation','删除立项+项目数据(mysql)','mysql_delete_project_and_initiation',NULL,NULL,3,1,0,'2025-04-10 10:47:11',1695984245211742209,'2025-11-25 14:11:23',1248084109452902400),(1910162857580855298,'system','workOrderType',NULL,'mysql_delete_project_initiation','删除立项数据(mysql)','mysql_delete_project_initiation',NULL,NULL,1,1,0,'2025-04-10 10:48:09',1695984245211742209,'2025-11-25 14:11:32',1248084109452902400),(1910206477172252673,'system','workOrderType',NULL,'postgresql_delete_project_initiation','删除立项数据(postgresql)','postgresql_delete_project_initiation',NULL,NULL,4,1,0,'2025-04-10 13:41:29',1695984245211742209,'2025-11-25 14:11:05',1248084109452902400),(1910206721498849281,'system','workOrderType',NULL,'postgresql_delete_project','删除项目数据(postgresql)','postgresql_delete_project',NULL,NULL,5,1,0,'2025-04-10 13:42:27',1695984245211742209,'2025-11-25 14:11:00',1248084109452902400),(1910206892739698690,'system','workOrderType',NULL,'postgresql_delete_project_and_initiation','删除项目+立项数据(postgresql)','postgresql_delete_project_and_initiation',NULL,NULL,6,1,0,'2025-04-10 13:43:08',1695984245211742209,'2025-11-25 14:10:54',1248084109452902400),(1910209053477347330,'system','orderField',NULL,'project_code','项目编号','project_code',NULL,NULL,1,1,0,'2025-04-10 13:51:43',1695984245211742209,'2025-04-10 13:51:43',1695984245211742209),(1910209138512666625,'system','orderField',NULL,'project_name','项目名称','project_name',NULL,NULL,2,1,0,'2025-04-10 13:52:03',1695984245211742209,'2025-11-25 14:13:17',1248084109452902400),(1910209405404618753,'system','orderField','','initiation_code','立项编码','initiation_code',NULL,NULL,4,1,0,'2025-04-10 13:53:07',1695984245211742209,'2025-11-25 14:12:55',1248084109452902400),(1910209470420525058,'system','orderField',NULL,'initiation_name','立项名称','initiation_name',NULL,NULL,3,1,0,'2025-04-10 13:53:22',1695984245211742209,'2025-11-25 14:13:23',1248084109452902400),(1914972927593111554,'system','positionStatus',NULL,'01','在职','1',NULL,NULL,1,1,0,'2025-04-23 17:21:39',1248084109452902400,'2025-04-23 17:21:39',1248084109452902400),(1914973011357556738,'system','positionStatus',NULL,'02','请假','2',NULL,NULL,2,1,0,'2025-04-23 17:21:59',1248084109452902400,'2025-04-23 17:21:59',1248084109452902400),(1914973057817862146,'system','positionStatus',NULL,'03','离职','3',NULL,NULL,3,1,0,'2025-04-23 17:22:10',1248084109452902400,'2025-04-23 17:22:10',1248084109452902400),(1940698104810278914,'system','organizationStructureType',NULL,'0','无层级','0',NULL,NULL,1,1,0,'2025-07-03 17:04:19',1248084109452902400,'2025-07-03 17:04:19',1248084109452902400),(1940698189497470977,'system','organizationStructureType',NULL,'1','一级结构','1',NULL,NULL,2,1,0,'2025-07-03 17:04:39',1248084109452902400,'2025-07-03 17:04:39',1248084109452902400),(1940698239288053762,'system','organizationStructureType',NULL,'2','二级结构','2',NULL,NULL,3,1,0,'2025-07-03 17:04:51',1248084109452902400,'2025-07-03 17:04:51',1248084109452902400),(1940698281956708354,'system','organizationStructureType',NULL,'-1','树形结构','-1',NULL,NULL,1,1,0,'2025-07-03 17:05:02',1248084109452902400,'2025-07-03 17:05:02',1248084109452902400),(1968604214312742912,'system','authType',NULL,'0','人工认证','0',NULL,NULL,1,1,0,'2025-09-26 09:10:44',1248084109452902400,'2025-09-26 09:10:44',1248084109452902400),(1968604214312742913,'system','authType',NULL,'1','CA认证','1',NULL,NULL,2,1,0,'2025-09-26 09:10:44',1248084109452902400,'2025-09-26 09:10:44',1248084109452902400),(1993200483463397378,'system','workOrderType',NULL,'mysql_delete_warning','删除预警数据(mysql)','mysql_delete_warning',NULL,NULL,4,1,0,'2025-11-25 14:10:02',1248084109452902400,'2025-11-25 14:11:16',1248084109452902400),(1993201188421042178,'system','orderField',NULL,'warning_item','预警事项','warning_item',NULL,NULL,5,1,0,'2025-11-25 14:12:50',1248084109452902400,'2025-11-25 14:12:50',1248084109452902400),(1993210210356363266,'system','orderField',NULL,'id','主键ID','id',NULL,NULL,0,1,0,'2025-11-25 14:48:41',1248084109452902400,'2025-11-25 14:48:41',1248084109452902400),(2061006000000000101,NULL,'oss_purpose',NULL,'AUDIT_ARCHIVE','审计归档','AUDIT_ARCHIVE',NULL,'系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',1,1,0,'2026-10-06 07:26:21',0,NULL,0),(2061006000000000102,NULL,'oss_purpose',NULL,'AUDIT_QUERY_RESULT','历史审计查询结果','AUDIT_QUERY_RESULT',NULL,'系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',2,1,0,'2026-10-06 07:26:21',0,NULL,0),(2061006000000000103,NULL,'oss_purpose',NULL,'BUSINESS_ATTACHMENT','业务附件','BUSINESS_ATTACHMENT',NULL,'系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',3,1,0,'2026-10-06 07:26:21',0,NULL,0),(2061006000000000104,NULL,'oss_purpose',NULL,'PUBLIC_ASSET','公共资源','PUBLIC_ASSET',NULL,'系统内置编码；PUBLIC_ASSET不自动公开桶；禁用不破坏历史读取',4,1,0,'2026-10-06 07:26:21',0,NULL,0),(2061006000000000201,NULL,'oss_client_type',NULL,'minio','MinIO','minio',NULL,'系统内置编码；保存时必须启用',1,1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000202,NULL,'oss_client_type',NULL,'aliyun','阿里云 OSS','aliyun',NULL,'系统内置编码；保存时必须启用',2,1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000203,NULL,'oss_client_type',NULL,'rustfs','RustFS','rustfs',NULL,'系统内置编码；保存时必须启用',3,1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000301,NULL,'oss_service_code',NULL,'apollo-user-center','用户中心','apollo-user-center',NULL,'系统内置编码；分发仍按当前部署允许范围收敛',1,1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000302,NULL,'oss_service_code',NULL,'apollo-file','文件服务','apollo-file',NULL,'系统内置编码；分发仍按当前部署允许范围收敛',2,1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000303,NULL,'oss_service_code',NULL,'apollo-dataflow','数据流服务','apollo-dataflow',NULL,'系统内置编码；分发仍按当前部署允许范围收敛',3,1,0,'2026-10-08 01:53:25',0,NULL,0);
/*!40000 ALTER TABLE `sys_dict` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_dict_category`
--

LOCK TABLES `sys_dict_category` WRITE;
/*!40000 ALTER TABLE `sys_dict_category` DISABLE KEYS */;
INSERT INTO `sys_dict_category` VALUES (1,'system','area_level','行政区级','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2024-04-18 10:27:41',1413702958458339329),(2,'system','fieldType','数据类型','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(3,'system','grantType','授权模式','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2024-05-10 15:19:26',1248084109452902400),(4,'system','applicationType','应用类型','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(5,'system','organizationType','组织类型','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(6,'business','enterpriseType','企业类型','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(7,'system','templateType','模板类型','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(8,'business','enterpriseApplyResult','企业认证结果','',1,0,'2023-06-07 14:45:43',1413702958458339329,'2023-06-07 14:45:43',1413702958458339329),(11,'system','roleType','角色类型','',1,0,'2024-04-17 10:59:28',1413702958458339329,'2024-04-17 10:59:28',1413702958458339329),(12,'system','userType','用户类型','',1,0,'2024-04-17 11:07:46',1413702958458339329,'2024-04-17 11:07:46',1413702958458339329),(13,'system','protocol','协议类型','',1,0,'2024-05-10 14:31:41',1248084109452902400,'2024-05-10 14:31:41',1248084109452902400),(14,'system','responseType','响应类型','应用程序授予的响应类型',1,0,'2024-05-10 16:15:40',1248084109452902400,'2024-05-10 16:15:40',1248084109452902400),(16,'system','oauthScopes','权限范围','',1,0,'2024-05-10 17:22:52',1248084109452902400,'2024-05-10 17:22:52',1248084109452902400),(17,'system','scopeType','授权类型','',1,0,'2024-05-13 09:22:54',1248084109452902400,'2024-05-13 09:22:54',1248084109452902400),(19,'system','platformType','平台类型','',1,0,'2024-05-23 15:16:16',1248084109452902400,'2024-05-23 15:16:16',1248084109452902400),(20,'system','identitySourceType','社会化身份源类型','',1,0,'2024-05-27 09:28:29',1248084109452902400,'2024-05-27 09:28:29',1248084109452902400),(21,'system','menuType','菜单类型','',1,0,'2024-05-27 17:11:53',1248084109452902400,'2024-05-27 17:11:53',1248084109452902400),(22,'system','positionType','菜单位置','',1,0,'2024-05-27 17:31:53',1248084109452902400,'2024-05-27 17:32:06',1248084109452902400),(23,'business','registerSource','企业注册来源','',1,0,'2024-05-29 15:11:42',1248084109452902400,'2024-05-29 15:11:42',1248084109452902400),(1910159757000343554,'business','workOrderType','工单类型','',1,0,'2025-04-10 10:35:50',1695984245211742209,'2025-04-10 15:00:33',1695984245211742209),(1910208932199047169,'business','orderField','工单字段','',1,0,'2025-04-10 13:51:14',1695984245211742209,'2025-04-10 15:00:30',1695984245211742209),(1914972772512915458,'system','positionStatus','职位状态','',1,0,'2025-04-23 17:21:02',1248084109452902400,'2025-04-23 17:21:02',1248084109452902400),(1940697771396665345,'system','organizationStructureType','组织结构类型',NULL,1,0,'2025-07-03 17:03:00',1248084109452902400,'2025-07-03 17:03:00',1248084109452902400),(2061006000000000100,'system','oss_purpose','文件存储用途','内置用途编码不可改写或删除；禁用仅限制新建新绑定',1,0,'2026-10-06 07:26:21',0,NULL,0),(2061006000000000200,'system','oss_client_type','OSS供应商类型','内置供应商类型编码；展示名称可按权限调整',1,0,'2026-10-08 01:53:25',0,NULL,0),(2061006000000000300,'system','oss_service_code','OSS消费服务','统一服务目录；分发仍按当前部署允许范围收敛',1,0,'2026-10-08 01:53:25',0,NULL,0);
/*!40000 ALTER TABLE `sys_dict_category` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_enterprise`
--

LOCK TABLES `sys_enterprise` WRITE;
/*!40000 ALTER TABLE `sys_enterprise` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_enterprise` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_enterprise_auth`
--

LOCK TABLES `sys_enterprise_auth` WRITE;
/*!40000 ALTER TABLE `sys_enterprise_auth` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_enterprise_auth` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_enterprise_ca`
--

LOCK TABLES `sys_enterprise_ca` WRITE;
/*!40000 ALTER TABLE `sys_enterprise_ca` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_enterprise_ca` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_enterprise_qualification`
--

LOCK TABLES `sys_enterprise_qualification` WRITE;
/*!40000 ALTER TABLE `sys_enterprise_qualification` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_enterprise_qualification` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_enterprise_subject`
--

LOCK TABLES `sys_enterprise_subject` WRITE;
/*!40000 ALTER TABLE `sys_enterprise_subject` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_enterprise_subject` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_iam_audit_outbox`
--

LOCK TABLES `sys_iam_audit_outbox` WRITE;
/*!40000 ALTER TABLE `sys_iam_audit_outbox` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_iam_audit_outbox` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_iam_audit_record`
--

LOCK TABLES `sys_iam_audit_record` WRITE;
/*!40000 ALTER TABLE `sys_iam_audit_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_iam_audit_record` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_iam_event`
--

LOCK TABLES `sys_iam_event` WRITE;
/*!40000 ALTER TABLE `sys_iam_event` DISABLE KEYS */;
INSERT INTO `sys_iam_event` VALUES (2110252320695558145,'58c3fc1d-5abc-467d-9e90-418c1c731074','IAM_RUNTIME','bff-session-invalid',1,'WARNING','session_invalid','2026-10-14 14:12:14.484','2026-10-14 14:12:14.494','b9ea1dba-0f86-4d34-9fbd-a53cd43cd54c',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2110252321337286657,'0ae45bdc-3fde-4ea7-b5e8-896ef29893b9','IAM_RUNTIME','sensitive-endpoint-protection',1,'SUCCESS',NULL,'2026-10-14 14:12:14.655','2026-10-14 14:12:14.657','unknown',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2110252335098798082,'b8c10f63-5e5f-415c-b882-51b46c0dc1b2','FLOW','TASK_STARTED',1,'FAILURE',NULL,'2026-10-14 14:12:17.934','2026-10-14 14:12:17.937','unknown',NULL,'master','master',NULL,'browser-default','authentication','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"authentication\",\"clientId\":\"master\"}'),(2110252335098798083,'cbe9ead1-51a9-4f36-b784-51cc2fcf8d7a','FLOW','TASK_STARTED',1,'FAILURE',NULL,'2026-10-14 14:12:17.936','2026-10-14 14:12:17.938','unknown',NULL,'master','master',NULL,'browser-default','identity-verification','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"identity-verification\",\"clientId\":\"master\"}'),(2110252335098798084,'1f0e9459-aa8b-4af7-9e0c-cd9fa85575d2','FLOW','TASK_COMPLETED',1,'SUCCESS',NULL,'2026-10-14 14:12:17.936','2026-10-14 14:12:17.938','unknown',NULL,'master','master',NULL,'browser-default','authentication','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"authentication\",\"clientId\":\"master\"}'),(2110252335102992385,'4c6a2df8-6a02-4fde-97b7-d2262cb184f3','FLOW','TASK_COMPLETED',1,'SUCCESS',NULL,'2026-10-14 14:12:17.936','2026-10-14 14:12:17.938','unknown',NULL,'master','master',NULL,'browser-default','identity-verification','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"identity-verification\",\"clientId\":\"master\"}'),(2110252335153324033,'8268c139-a0d6-4e33-8974-b367fed2dde1','FLOW','TASK_SKIPPED',1,'SUCCESS','condition','2026-10-14 14:12:17.949','2026-10-14 14:12:17.950','unknown',NULL,'master','master',NULL,'browser-default','verification','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"verification\",\"clientId\":\"master\"}'),(2110252335153324034,'14b73628-af33-4bc3-8677-a6b9ca556c11','FLOW','GROUP_SKIPPED',1,'SUCCESS','condition','2026-10-14 14:12:17.948','2026-10-14 14:12:17.950','unknown',NULL,'master','master',NULL,'browser-default',NULL,'52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"clientId\":\"master\"}'),(2110252335157518338,'21972d05-9908-4111-a90e-1d72a1a8fb64','FLOW','TASK_STARTED',1,'FAILURE',NULL,'2026-10-14 14:12:17.949','2026-10-14 14:12:17.950','unknown',NULL,'master','master',NULL,'browser-default','consent','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"consent\",\"clientId\":\"master\"}'),(2110252335249793025,'deacdb57-ce15-4235-8188-1502a13252e5','FLOW','TASK_CHALLENGE',1,'WARNING',NULL,'2026-10-14 14:12:17.970','2026-10-14 14:12:17.973','unknown',NULL,'master','master',NULL,'browser-default','consent','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"consent\",\"clientId\":\"master\"}'),(2110252335279153153,'423a2a55-afbf-4911-b9a7-361c5eea856c','FLOW','EXECUTE',1,'WARNING',NULL,'2026-10-14 14:12:17.979','2026-10-14 14:12:17.981','unknown',NULL,'master','master',NULL,'browser-default',NULL,'52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"clientId\":\"master\"}'),(2110252335509839874,'66b783fd-56f5-4466-bd77-7f3225b8657f','IAM_RUNTIME','sso-session-created',1,'SUCCESS',NULL,'2026-10-14 14:12:18.035','2026-10-14 14:12:18.035','unknown',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2110252349195853826,'a259e63b-5445-4767-b1f6-5d4f8a11cb0b','FLOW','TASK_STARTED',1,'FAILURE',NULL,'2026-10-14 14:12:21.294','2026-10-14 14:12:21.298','unknown',NULL,'master','master',NULL,'browser-default','consent','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"consent\",\"clientId\":\"master\"}'),(2110252349229408258,'8a04e566-2abe-4415-9de2-b21a66dd469d','FLOW','TASK_COMPLETED',1,'SUCCESS',NULL,'2026-10-14 14:12:21.305','2026-10-14 14:12:21.306','unknown',NULL,'master','master',NULL,'browser-default','consent','52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"taskId\":\"consent\",\"clientId\":\"master\"}'),(2110252349233602561,'4c09182b-fd6a-4375-893b-6a9c0571cc52','FLOW','RESUME',1,'SUCCESS',NULL,'2026-10-14 14:12:21.307','2026-10-14 14:12:21.308','unknown',NULL,'master','master',NULL,'browser-default',NULL,'52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"flowKey\":\"browser-default\",\"clientId\":\"master\"}'),(2110252349334265857,'0eb283d2-91e8-49f1-9345-cd2211379b0f','AUTHORIZATION_SERVER','AUTHORIZATION',1,'SUCCESS',NULL,'2026-10-14 14:12:21.330','2026-10-14 14:12:21.331',NULL,'4c09182b-fd6a-4375-893b-6a9c0571cc52','master','master','authorization_code',NULL,NULL,'52772f72-68cb-4bd8-a65f-afbbbb68e40a',NULL,'{\"grantType\":\"authorization_code\",\"clientId\":\"master\"}'),(2110252349359431682,'bb74c23a-c9d0-44a5-85d9-7b55284118ed','IAM_RUNTIME','sso-session-created',1,'SUCCESS',NULL,'2026-10-14 14:12:21.337','2026-10-14 14:12:21.337','unknown',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2110252349481066498,'63ff17e1-8891-470c-9b6d-070c355d571e','IAM_RUNTIME','sensitive-endpoint-protection',1,'SUCCESS',NULL,'2026-10-14 14:12:21.367','2026-10-14 14:12:21.367','unknown',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL),(2110252350026326017,'9911d883-aff6-4a1e-83f4-113c9a1e2569','AUTHORIZATION_SERVER','TOKEN_ISSUED',1,'SUCCESS',NULL,'2026-10-14 14:12:21.495','2026-10-14 14:12:21.497',NULL,NULL,'master','master','authorization_code',NULL,NULL,NULL,NULL,'{\"grantType\":\"authorization_code\",\"clientId\":\"master\"}'),(2110252350135377922,'b128345d-9c98-4f66-a5ea-bcf31cd4e181','IAM_RUNTIME','bff-session-created',1,'SUCCESS',NULL,'2026-10-14 14:12:21.522','2026-10-14 14:12:21.522','c7e2065a-6a6b-4f67-b6f4-e769e0bc44cd',NULL,'master',NULL,NULL,NULL,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `sys_iam_event` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_iam_event_retention_lease`
--

LOCK TABLES `sys_iam_event_retention_lease` WRITE;
/*!40000 ALTER TABLE `sys_iam_event_retention_lease` DISABLE KEYS */;
INSERT INTO `sys_iam_event_retention_lease` VALUES (1,'iam-observability-retention',NULL,'2026-09-12 03:30:00.001','2026-09-12 03:30:00.001');
/*!40000 ALTER TABLE `sys_iam_event_retention_lease` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_iam_sign_key`
--

LOCK TABLES `sys_iam_sign_key` WRITE;
/*!40000 ALTER TABLE `sys_iam_sign_key` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_iam_sign_key` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_login_log`
--

LOCK TABLES `sys_login_log` WRITE;
/*!40000 ALTER TABLE `sys_login_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_login_log` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_menu`
--

LOCK TABLES `sys_menu` WRITE;
/*!40000 ALTER TABLE `sys_menu` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_menu` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_menu_attribute`
--

LOCK TABLES `sys_menu_attribute` WRITE;
/*!40000 ALTER TABLE `sys_menu_attribute` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_menu_attribute` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_mfa_trusted_device`
--

LOCK TABLES `sys_mfa_trusted_device` WRITE;
/*!40000 ALTER TABLE `sys_mfa_trusted_device` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_mfa_trusted_device` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oauth_scope`
--

LOCK TABLES `sys_oauth_scope` WRITE;
/*!40000 ALTER TABLE `sys_oauth_scope` DISABLE KEYS */;
INSERT INTO `sys_oauth_scope` VALUES (1,'openid','OIDC 基础','STANDARD',NULL,NULL,1,0,0,1,1,NULL,NULL,NULL,NULL),(2,'profile','用户资料','STANDARD',NULL,NULL,1,0,1,1,1,NULL,NULL,NULL,NULL),(3,'email','邮箱','STANDARD',NULL,NULL,1,0,1,1,1,NULL,NULL,NULL,NULL),(4,'phone','电话','STANDARD',NULL,NULL,1,0,1,1,1,NULL,NULL,NULL,NULL),(5,'address','地址','STANDARD',NULL,NULL,1,0,1,1,1,NULL,NULL,NULL,NULL),(6,'offline_access','离线访问','STANDARD',NULL,NULL,1,1,1,1,1,NULL,NULL,NULL,NULL),(7,'mfa','MFA 触发器','CUSTOM',NULL,NULL,1,0,0,0,1,NULL,NULL,NULL,NULL),(8,'mfa_status','MFA 绑定状态','CUSTOM',NULL,NULL,1,1,1,0,1,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `sys_oauth_scope` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_operate_log`
--

LOCK TABLES `sys_operate_log` WRITE;
/*!40000 ALTER TABLE `sys_operate_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_operate_log` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_organization`
--

LOCK TABLES `sys_organization` WRITE;
/*!40000 ALTER TABLE `sys_organization` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_organization` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_organization_attribute`
--

LOCK TABLES `sys_organization_attribute` WRITE;
/*!40000 ALTER TABLE `sys_organization_attribute` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_organization_attribute` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_organization_group`
--

LOCK TABLES `sys_organization_group` WRITE;
/*!40000 ALTER TABLE `sys_organization_group` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_organization_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_organization_region`
--

LOCK TABLES `sys_organization_region` WRITE;
/*!40000 ALTER TABLE `sys_organization_region` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_organization_region` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_config_publication`
--

LOCK TABLES `sys_oss_config_publication` WRITE;
/*!40000 ALTER TABLE `sys_oss_config_publication` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_config_publication` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_publication_config`
--

LOCK TABLES `sys_oss_publication_config` WRITE;
/*!40000 ALTER TABLE `sys_oss_publication_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_publication_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_publication_target`
--

LOCK TABLES `sys_oss_publication_target` WRITE;
/*!40000 ALTER TABLE `sys_oss_publication_target` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_publication_target` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_publication_tenant`
--

LOCK TABLES `sys_oss_publication_tenant` WRITE;
/*!40000 ALTER TABLE `sys_oss_publication_tenant` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_publication_tenant` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_purpose_binding`
--

LOCK TABLES `sys_oss_purpose_binding` WRITE;
/*!40000 ALTER TABLE `sys_oss_purpose_binding` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_purpose_binding` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_sealed_credential`
--

LOCK TABLES `sys_oss_sealed_credential` WRITE;
/*!40000 ALTER TABLE `sys_oss_sealed_credential` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_sealed_credential` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_storage_check_task`
--

LOCK TABLES `sys_oss_storage_check_task` WRITE;
/*!40000 ALTER TABLE `sys_oss_storage_check_task` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_storage_check_task` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_storage_config`
--

LOCK TABLES `sys_oss_storage_config` WRITE;
/*!40000 ALTER TABLE `sys_oss_storage_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_storage_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_upload_record`
--

LOCK TABLES `sys_oss_upload_record` WRITE;
/*!40000 ALTER TABLE `sys_oss_upload_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_upload_record` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_oss_upload_session`
--

LOCK TABLES `sys_oss_upload_session` WRITE;
/*!40000 ALTER TABLE `sys_oss_upload_session` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_oss_upload_session` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_parameter`
--

LOCK TABLES `sys_parameter` WRITE;
/*!40000 ALTER TABLE `sys_parameter` DISABLE KEYS */;
INSERT INTO `sys_parameter` VALUES (1,'master','system_name','系统名称','Sparkzxl Auth','系统名称描述',1,0,0,'2023-06-03 08:01:21',0,'2026-09-26 12:10:38',1248084109452902400);
/*!40000 ALTER TABLE `sys_parameter` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_passkey_credential`
--

LOCK TABLES `sys_passkey_credential` WRITE;
/*!40000 ALTER TABLE `sys_passkey_credential` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_passkey_credential` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_password_block`
--

LOCK TABLES `sys_password_block` WRITE;
/*!40000 ALTER TABLE `sys_password_block` DISABLE KEYS */;
INSERT INTO `sys_password_block` VALUES (1829087982540316674,'master','Gb123456',1,'2024-08-29 17:25:33',1248084109452902400,'2024-08-29 17:25:33',1248084109452902400),(1829087998017298433,'master','123456',1,'2024-08-29 17:25:36',1248084109452902400,'2024-08-29 17:25:36',1248084109452902400),(1925122390966095874,'master','9fpWK1v0ooEYBj0Y',1,'2025-05-21 17:32:00',1905147996079472641,'2025-05-21 17:32:00',1905147996079472641);
/*!40000 ALTER TABLE `sys_password_block` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_password_security`
--

LOCK TABLES `sys_password_security` WRITE;
/*!40000 ALTER TABLE `sys_password_security` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_password_security` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_definition`
--

LOCK TABLES `sys_platform_flow_definition` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_definition` DISABLE KEYS */;
INSERT INTO `sys_platform_flow_definition` VALUES (101,'browser-default','browser',1,'PUBLISHED',1,1,'浏览器登录','授权服务器默认浏览器登录流程','8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),(102,'direct-grant-default','direct-grant',1,'PUBLISHED',1,1,'直接授权','令牌端点直接授权流程','28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),(103,'social-login-default','social-login',1,'PUBLISHED',1,1,'社交登录','社交账号登录身份物化流程','7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),(104,'oauth2-client-login-default','oauth2-client-login',1,'PUBLISHED',1,1,'OAuth2 客户端登录','OAuth2 客户端登录身份物化流程','e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),(105,'oidc-client-login-default','oidc-client-login',1,'PUBLISHED',1,1,'OIDC 客户端登录','OIDC 客户端登录身份物化流程','33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538',0,0,'2026-09-07 08:47:51',0,'2026-09-07 08:47:51'),(2103836999873105922,'browser-default','browser',2,'DRAFT',1,NULL,NULL,NULL,NULL,0,1248084109452902400,'2026-09-26 21:20:03',NULL,NULL);
/*!40000 ALTER TABLE `sys_platform_flow_definition` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_edge`
--

LOCK TABLES `sys_platform_flow_edge` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_edge` DISABLE KEYS */;
INSERT INTO `sys_platform_flow_edge` VALUES (10001,101,'authentication','identity-verification','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-14 02:12:30'),(10002,101,'authentication',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-14 02:12:30'),(10003,101,'authentication','identity-verification','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-14 02:12:30'),(10011,101,'identity-verification','verification','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10012,101,'identity-verification',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10013,101,'identity-verification','verification','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10021,101,'verification','consent','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10022,101,'verification',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10023,101,'verification','consent','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10031,101,'consent',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),(10032,101,'consent',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10033,101,'consent',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),(10051,102,'verification',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),(10052,102,'verification',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10053,102,'verification',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),(10061,103,'social-profile-load-normalize','social-account-persistence','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10062,103,'social-profile-load-normalize',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10063,103,'social-profile-load-normalize','social-account-persistence','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10071,103,'social-account-persistence','social-login-ticket-issue','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10072,103,'social-account-persistence',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10073,103,'social-account-persistence','social-login-ticket-issue','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10161,103,'social-login-ticket-issue',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),(10162,103,'social-login-ticket-issue',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10163,103,'social-login-ticket-issue',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),(10171,104,'oauth2-userinfo','remote-profile-normalize','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10172,104,'oauth2-userinfo',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10173,104,'oauth2-userinfo','remote-profile-normalize','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10181,104,'remote-profile-normalize','local-principal-map','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10182,104,'remote-profile-normalize',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10183,104,'remote-profile-normalize','local-principal-map','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10191,104,'local-principal-map','local-identity-required','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10192,104,'local-principal-map',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10193,104,'local-principal-map','local-identity-required','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10201,104,'local-identity-required','client-login-policy','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10202,104,'local-identity-required',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10203,104,'local-identity-required','client-login-policy','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10211,104,'client-login-policy','authorized-client-persist','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10212,104,'client-login-policy',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10213,104,'client-login-policy','authorized-client-persist','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10221,104,'authorized-client-persist',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),(10222,104,'authorized-client-persist',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10223,104,'authorized-client-persist',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),(10231,105,'oidc-userinfo','oidc-verified-claims','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10232,105,'oidc-userinfo',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10233,105,'oidc-userinfo','oidc-verified-claims','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10241,105,'oidc-verified-claims','oidc-principal-map','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10242,105,'oidc-verified-claims',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10243,105,'oidc-verified-claims','oidc-principal-map','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10251,105,'oidc-principal-map','local-identity-required','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10252,105,'oidc-principal-map',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10253,105,'oidc-principal-map','local-identity-required','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10261,105,'local-identity-required','oidc-login-policy','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10262,105,'local-identity-required',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10263,105,'local-identity-required','oidc-login-policy','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10271,105,'oidc-login-policy','oidc-authorized-client-save','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10272,105,'oidc-login-policy',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10273,105,'oidc-login-policy','oidc-authorized-client-save','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10281,105,'oidc-authorized-client-save','oidc-session-or-ticket-issue','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-07 08:47:51'),(10282,105,'oidc-authorized-client-save',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10283,105,'oidc-authorized-client-save','oidc-session-or-ticket-issue','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-07 08:47:51'),(10291,105,'oidc-session-or-ticket-issue',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-07 08:47:51'),(10292,105,'oidc-session-or-ticket-issue',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-07 08:47:51'),(10293,105,'oidc-session-or-ticket-issue',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-07 08:47:51'),(2103836999982157826,2103836999873105922,'authentication','identity-verification','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-26 21:20:03'),(2103836999986352130,2103836999873105922,'consent',NULL,'NEXT',1,'SUCCESS','默认成功结束',10,'2026-09-26 21:20:03'),(2103836999994740738,2103836999873105922,'identity-verification','verification','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-26 21:20:03'),(2103837000003129346,2103836999873105922,'verification','consent','NEXT',1,'SUCCESS','默认成功路径',10,'2026-09-26 21:20:03'),(2103837000011517953,2103836999873105922,'authentication',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-26 21:20:03'),(2103837000015712258,2103836999873105922,'consent',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-26 21:20:03'),(2103837000024100866,2103836999873105922,'identity-verification',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-26 21:20:03'),(2103837000028295170,2103836999873105922,'verification',NULL,'TERMINATE',1,'ERROR','任务错误结束',20,'2026-09-26 21:20:03'),(2103837000036683778,2103836999873105922,'authentication','identity-verification','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-26 21:20:03'),(2103837000040878082,2103836999873105922,'consent',NULL,'NEXT',1,'SKIPPED','任务跳过结束',30,'2026-09-26 21:20:03'),(2103837000049266690,2103836999873105922,'identity-verification','verification','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-26 21:20:03'),(2103837000057655297,2103836999873105922,'verification','consent','NEXT',1,'SKIPPED','任务跳过继续',30,'2026-09-26 21:20:03');
/*!40000 ALTER TABLE `sys_platform_flow_edge` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_event_outbox`
--

LOCK TABLES `sys_platform_flow_event_outbox` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_event_outbox` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_platform_flow_event_outbox` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_execution`
--

LOCK TABLES `sys_platform_flow_execution` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_execution` DISABLE KEYS */;
INSERT INTO `sys_platform_flow_execution` VALUES (1000,101,'authentication','authentication','REQUIRED',NULL,NULL,'2026-09-14 02:12:30'),(1001,101,'identity-verification','identity-verification','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1002,101,'verification','verification','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1003,101,'consent','consent','CONDITIONAL','consent-condition',NULL,'2026-09-07 08:47:51'),(1005,102,'verification','verification','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1006,103,'social-profile-load-normalize','social-profile-load-normalize','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1007,103,'social-account-persistence','social-account-persistence','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1016,103,'social-login-ticket-issue','social-login-ticket-issue','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1017,104,'oauth2-userinfo','oauth2-userinfo','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1018,104,'remote-profile-normalize','remote-profile-normalize','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1019,104,'local-principal-map','local-principal-map','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1020,104,'local-identity-required','local-identity-required','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1021,104,'client-login-policy','client-login-policy','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1022,104,'authorized-client-persist','authorized-client-persist','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1023,105,'oidc-userinfo','oidc-userinfo','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1024,105,'oidc-verified-claims','oidc-verified-claims','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1025,105,'oidc-principal-map','oidc-principal-map','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1026,105,'local-identity-required','local-identity-required','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1027,105,'oidc-login-policy','oidc-login-policy','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1028,105,'oidc-authorized-client-save','oidc-authorized-client-save','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(1029,105,'oidc-session-or-ticket-issue','oidc-session-or-ticket-issue','REQUIRED',NULL,NULL,'2026-09-07 08:47:51'),(2103836999923437569,2103836999873105922,'authentication','authentication','REQUIRED',NULL,NULL,'2026-09-26 21:20:03'),(2103836999936020482,2103836999873105922,'identity-verification','identity-verification','REQUIRED',NULL,NULL,'2026-09-26 21:20:03'),(2103836999944409090,2103836999873105922,'verification','verification','REQUIRED',NULL,NULL,'2026-09-26 21:20:03'),(2103836999948603393,2103836999873105922,'consent','consent','CONDITIONAL','consent-condition',NULL,'2026-09-26 21:20:03');
/*!40000 ALTER TABLE `sys_platform_flow_execution` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_group`
--

LOCK TABLES `sys_platform_flow_group` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_group` DISABLE KEYS */;
INSERT INTO `sys_platform_flow_group` VALUES (2001,101,'secondary-verification','SUBFLOW','CONDITIONAL','verification-required-condition',NULL,'verification',10,'2026-09-13 14:24:11');
/*!40000 ALTER TABLE `sys_platform_flow_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_platform_flow_resolution_audit`
--

LOCK TABLES `sys_platform_flow_resolution_audit` WRITE;
/*!40000 ALTER TABLE `sys_platform_flow_resolution_audit` DISABLE KEYS */;
INSERT INTO `sys_platform_flow_resolution_audit` VALUES (2110252335019106306,'master','master','browser','platform-default','browser-default',1,'RESOLVED',NULL,NULL,'2026-10-14 14:12:18'),(2110252349158105089,'master','master','browser','platform-default','browser-default',1,'RESOLVED','version-pinned resume',NULL,'2026-10-14 14:12:21');
/*!40000 ALTER TABLE `sys_platform_flow_resolution_audit` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_position`
--

LOCK TABLES `sys_position` WRITE;
/*!40000 ALTER TABLE `sys_position` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_position` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_protected_field_bulk_task`
--

LOCK TABLES `sys_protected_field_bulk_task` WRITE;
/*!40000 ALTER TABLE `sys_protected_field_bulk_task` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_protected_field_bulk_task` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_protected_field_bulk_task_field`
--

LOCK TABLES `sys_protected_field_bulk_task_field` WRITE;
/*!40000 ALTER TABLE `sys_protected_field_bulk_task_field` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_protected_field_bulk_task_field` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_protected_field_mode_state`
--

LOCK TABLES `sys_protected_field_mode_state` WRITE;
/*!40000 ALTER TABLE `sys_protected_field_mode_state` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_protected_field_mode_state` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_protected_field_reveal_audit`
--

LOCK TABLES `sys_protected_field_reveal_audit` WRITE;
/*!40000 ALTER TABLE `sys_protected_field_reveal_audit` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_protected_field_reveal_audit` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_protected_field_value`
--

LOCK TABLES `sys_protected_field_value` WRITE;
/*!40000 ALTER TABLE `sys_protected_field_value` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_protected_field_value` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_recovery_code`
--

LOCK TABLES `sys_recovery_code` WRITE;
/*!40000 ALTER TABLE `sys_recovery_code` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_recovery_code` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_resource`
--

LOCK TABLES `sys_resource` WRITE;
/*!40000 ALTER TABLE `sys_resource` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_resource` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_role_attribute`
--

LOCK TABLES `sys_role_attribute` WRITE;
/*!40000 ALTER TABLE `sys_role_attribute` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_role_attribute` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_role_authority`
--

LOCK TABLES `sys_role_authority` WRITE;
/*!40000 ALTER TABLE `sys_role_authority` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_role_authority` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_role_group`
--

LOCK TABLES `sys_role_group` WRITE;
/*!40000 ALTER TABLE `sys_role_group` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_role_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_roles`
--

LOCK TABLES `sys_roles` WRITE;
/*!40000 ALTER TABLE `sys_roles` DISABLE KEYS */;
INSERT INTO `sys_roles` VALUES (100,'master','admin','master','管理员','平台管理员',1,1,0,'2023-06-03 08:01:53',0,'2023-10-08 10:00:08',1413702958458339329);
/*!40000 ALTER TABLE `sys_roles` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_scope_claim_mapper`
--

LOCK TABLES `sys_scope_claim_mapper` WRITE;
/*!40000 ALTER TABLE `sys_scope_claim_mapper` DISABLE KEYS */;
INSERT INTO `sys_scope_claim_mapper` VALUES (1,'mfa_status','mfa_enabled','USER_ATTRIBUTE','mfa_enabled','USERINFO,ID_TOKEN',1,1,10,1,NULL,NULL,NULL,NULL),(2,'mfa_status','mfa_factors','USER_ATTRIBUTE','mfa_factors','USERINFO,ID_TOKEN',1,1,20,1,NULL,NULL,NULL,NULL);
/*!40000 ALTER TABLE `sys_scope_claim_mapper` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_sms_record`
--

LOCK TABLES `sys_sms_record` WRITE;
/*!40000 ALTER TABLE `sys_sms_record` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_sms_record` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_social_provider`
--

LOCK TABLES `sys_social_provider` WRITE;
/*!40000 ALTER TABLE `sys_social_provider` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_social_provider` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_social_provider_config`
--

LOCK TABLES `sys_social_provider_config` WRITE;
/*!40000 ALTER TABLE `sys_social_provider_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_social_provider_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_social_provider_secret_audit`
--

LOCK TABLES `sys_social_provider_secret_audit` WRITE;
/*!40000 ALTER TABLE `sys_social_provider_secret_audit` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_social_provider_secret_audit` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_social_user`
--

LOCK TABLES `sys_social_user` WRITE;
/*!40000 ALTER TABLE `sys_social_user` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_social_user` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_station`
--

LOCK TABLES `sys_station` WRITE;
/*!40000 ALTER TABLE `sys_station` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_station` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_station_attribute`
--

LOCK TABLES `sys_station_attribute` WRITE;
/*!40000 ALTER TABLE `sys_station_attribute` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_station_attribute` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_station_group`
--

LOCK TABLES `sys_station_group` WRITE;
/*!40000 ALTER TABLE `sys_station_group` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_station_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_template`
--

LOCK TABLES `sys_template` WRITE;
/*!40000 ALTER TABLE `sys_template` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_template` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_template_field`
--

LOCK TABLES `sys_template_field` WRITE;
/*!40000 ALTER TABLE `sys_template_field` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_template_field` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_user_attribute`
--

LOCK TABLES `sys_user_attribute` WRITE;
/*!40000 ALTER TABLE `sys_user_attribute` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_user_attribute` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_user_consent`
--

LOCK TABLES `sys_user_consent` WRITE;
/*!40000 ALTER TABLE `sys_user_consent` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_user_consent` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_user_group`
--

LOCK TABLES `sys_user_group` WRITE;
/*!40000 ALTER TABLE `sys_user_group` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_user_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_user_role_relation`
--

LOCK TABLES `sys_user_role_relation` WRITE;
/*!40000 ALTER TABLE `sys_user_role_relation` DISABLE KEYS */;
INSERT INTO `sys_user_role_relation` VALUES (2108381179177627650,1248084109452902400,0,'role','100','2026-10-09 10:17:00','2026-10-09 10:17:00','master');
/*!40000 ALTER TABLE `sys_user_role_relation` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_user_verification_credential`
--

LOCK TABLES `sys_user_verification_credential` WRITE;
/*!40000 ALTER TABLE `sys_user_verification_credential` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_user_verification_credential` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_users`
--

LOCK TABLES `sys_users` WRITE;
/*!40000 ALTER TABLE `sys_users` DISABLE KEYS */;
INSERT INTO `sys_users` VALUES (1248084109452902400,'master','0a1b11b51ae74d2abfba55ff7955b7d0','master','RBAC0','admin','管理员','管理员','$2a$10$TgA5OA2E78dHG8cvK6w8eeh8FhYR.cvZTIay9TezpCvfRV5kemiHS',NULL,NULL,0,'2001-05-17','男',NULL,0,'','',1,0,1,'2023-06-06 01:42:17',1413702958458339329,'2026-09-14 02:51:11',1413702958458339329,5);
/*!40000 ALTER TABLE `sys_users` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_verification_challenge`
--

LOCK TABLES `sys_verification_challenge` WRITE;
/*!40000 ALTER TABLE `sys_verification_challenge` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_verification_challenge` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_webauthn_challenge`
--

LOCK TABLES `sys_webauthn_challenge` WRITE;
/*!40000 ALTER TABLE `sys_webauthn_challenge` DISABLE KEYS */;
INSERT INTO `sys_webauthn_challenge` VALUES ('921e7fd3-148a-49ff-94ba-2babd5ed95c2','master',NULL,'qZ9OGk1BtvROYig7Wv3GGP9JHCH-5HOnDagXs0-bhGw','master','SvHlousHUxL6EjMSfNEItPG726GTREfIWqPbrPskqMk','localhost','http://localhost:3000','AUTHENTICATION','PENDING',0,'2026-10-14 14:14:16',NULL,NULL,NULL,NULL,'2026-10-14 14:12:16','{\"publicKeyCredentialRequestOptions\":{\"challenge\":\"S6NTdekRFkB-iJ8nozzCHXPVLlB82Gs1nVKUB8N5Al4\",\"timeout\":120000,\"hints\":[],\"rpId\":\"localhost\",\"userVerification\":\"required\",\"extensions\":{}}}','{\"challengeTtl\":120000,\"timeout\":120000,\"userVerification\":\"REQUIRED\",\"residentKey\":\"REQUIRED\",\"authenticatorAttachment\":null,\"allowedAlgorithms\":[\"ES256\",\"RS256\"],\"maxCredentialsPerUser\":10,\"aaguidList\":[],\"aaguidPolicy\":\"MONITOR\",\"attestationPolicy\":\"MONITOR\",\"backupPolicy\":\"MONITOR\",\"policyVersion\":\"apollo-passkey-policy-v1\"}');
/*!40000 ALTER TABLE `sys_webauthn_challenge` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_work_order`
--

LOCK TABLES `sys_work_order` WRITE;
/*!40000 ALTER TABLE `sys_work_order` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_work_order` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_work_order_execute_trace`
--

LOCK TABLES `sys_work_order_execute_trace` WRITE;
/*!40000 ALTER TABLE `sys_work_order_execute_trace` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_work_order_execute_trace` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_work_order_template`
--

LOCK TABLES `sys_work_order_template` WRITE;
/*!40000 ALTER TABLE `sys_work_order_template` DISABLE KEYS */;
INSERT INTO `sys_work_order_template` VALUES (2010640159969075201,'mysql_delete_project','MYSQL-删除项目模板','delete from cns_competent_unit_inspection_record where project_code IN ({{pre.project_code}});\ndelete from cns_completion_acceptance where project_code IN ({{pre.project_code}});\ndelete from cns_completion_application where project_code IN ({{pre.project_code}});\ndelete from cns_construction_unit_check_record where project_code IN ({{pre.project_code}});\ndelete from cns_construction_unit_safe_record where project_code IN ({{pre.project_code}});\ndelete from cns_construction_week_report where project_code IN ({{pre.project_code}});\ndelete from cns_discipline_inspection_record where project_code IN ({{pre.project_code}});\ndelete from cns_project_commencement_record where project_code IN ({{pre.project_code}});\ndelete from cns_proprietor_record where project_code IN ({{pre.project_code}});\ndelete from cns_proprietor_supervise_record where project_code IN ({{pre.project_code}});\ndelete from cns_rectification where project_code IN ({{pre.project_code}});\ndelete from cns_rectification_record where project_code IN ({{pre.project_code}});\ndelete from cns_rectification_verify_record where project_code IN ({{pre.project_code}});\ndelete from cns_supervisor_unit_record where project_code IN ({{pre.project_code}});\n\n-- 保证金\ndelete from margin_guarantee where project_code IN ({{pre.project_code}});\ndelete from margin_guarantee_payment_record where project_code IN ({{pre.project_code}});\ndelete from project_order_payment_record where project_code IN ({{pre.project_code}});\ndelete from project_performance_appraise where project_code IN ({{pre.project_code}});\ndelete from margin_cancellation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\n\n-- PT 招标项目\ndelete from pt_contract_unit where project_code IN ({{pre.project_code}});\ndelete from pt_project where project_code IN ({{pre.project_code}});\ndelete from pt_project_approval_enter where project_code IN ({{pre.project_code}});\ndelete from pt_project_change_info where project_code IN ({{pre.project_code}});\ndelete from pt_project_comment where project_code IN ({{pre.project_code}});\ndelete from pt_project_complain where project_code IN ({{pre.project_code}});\ndelete from pt_project_completion_settlement where project_code IN ({{pre.project_code}});\ndelete from pt_project_contract where project_code IN ({{pre.project_code}});\ndelete from pt_project_contract_payment_plan where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pt_project_contract_unit_member where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pt_project_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_file where project_code IN ({{pre.project_code}});\ndelete from pt_project_investment where project_code IN ({{pre.project_code}});\ndelete from pt_project_invitation where project_code IN ({{pre.project_code}});\ndelete from pt_project_invitation_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_manager_entry_record where project_code IN ({{pre.project_code}});\ndelete from pt_project_member where project_code IN ({{pre.project_code}});\ndelete from pt_project_order where project_code IN ({{pre.project_code}});\ndelete from pt_project_section where project_code IN ({{pre.project_code}});\ndelete from pt_project_state_flow where project_code IN ({{pre.project_code}});\ndelete from pt_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from pt_section_tender_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_additional_file where project_code IN ({{pre.project_code}});\n\n-- PUR 采购项目\ndelete from pur_project where project_code IN ({{pre.project_code}});\ndelete from pur_project_acceptance where project_code IN ({{pre.project_code}});\ndelete from pur_project_change_info where project_code IN ({{pre.project_code}});\ndelete from pur_project_contract where project_code IN ({{pre.project_code}});\ndelete from pur_project_contract_party where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pur_project_contract_payment_plan where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pur_project_enterprise where project_code IN ({{pre.project_code}});\ndelete from pur_project_file where project_code IN ({{pre.project_code}});\ndelete from pur_project_member where project_code IN ({{pre.project_code}});\ndelete from pur_project_order where project_code IN ({{pre.project_code}});\ndelete from pur_project_section where project_code IN ({{pre.project_code}});\ndelete from pur_project_selected_in where project_code IN ({{pre.project_code}});\ndelete from pur_project_settlement where project_code IN ({{pre.project_code}});\ndelete from pur_project_state_flow where project_code IN ({{pre.project_code}});\ndelete from pur_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from pur_project_additional_file where project_code IN ({{pre.project_code}});\n\n-- SYS 系统表\ndelete from sys_todo_item_user where todo_item_id IN (SELECT id FROM sys_todo_item where project_code IN ({{pre.project_code}}));\ndelete from sys_todo_item where project_code IN ({{pre.project_code}});\ndelete from sys_warning_close WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_enterprise_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_personnel_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_reply WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_subject_data WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_subject WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_supervision WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_opt_record_attribute WHERE opt_record_id IN (SELECT id FROM sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}})));\ndelete from sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_info where project_code IN ({{pre.project_code}});\n\n-- TR 交易相关\ndelete from tr_project_invitation_letter where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_consult_meeting where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_member where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_result where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_result_detail where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_bid_opening_detail where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_bid_respondent where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_trading_task where project_code IN ({{pre.project_code}});\ndelete from tr_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from tr_project_transaction_exception where project_code IN ({{pre.project_code}});\ndelete from tr_project_transaction_file where project_code IN ({{pre.project_code}});\ndelete from tr_trading_announcement where project_code IN ({{pre.project_code}});\n\n-- 施工考勤\ndelete from pt_project_construction_attendance_month where project_code IN ({{pre.project_code}});\ndelete from pt_project_construction_member where project_code IN ({{pre.project_code}});\ndelete from pt_project_construction_member_attendance where project_code IN ({{pre.project_code}});\ndelete from pt_project_supervisor_member where project_code IN ({{pre.project_code}});\n\n-- 文件模板配置\ndelete from pt_project_file_template_config where project_code IN ({{pre.project_code}});\ndelete from pur_project_file_template_config where project_code IN ({{pre.project_code}});\n\n-- 代理企业申请\ndelete from sys_agency_enterprise_apply where project_code IN ({{pre.project_code}});\n\n-- 停工\ndelete from pt_project_discontinuation where project_code IN ({{pre.project_code}});\ndelete from pur_project_discontinuation where project_code IN ({{pre.project_code}});\n\n-- 会议室预约\ndelete from sys_room_reservation_file where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_file_config where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_snapshot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_time_slot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation where project_code IN ({{pre.project_code}});\n\n-- 统计\ndelete from stat_project_contract where project_code IN ({{pre.project_code}});\n\n-- 数据权限\ndelete from pt_project_data_scope where project_code IN ({{pre.project_code}});\ndelete from pur_project_data_scope where project_code IN ({{pre.project_code}});\ndelete from pr_project_data_scope where project_code IN ({{pre.project_code}});\n\n-- 快照\ndelete from pt_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_payment_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_order_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\n\n-- 工作流\ndelete from workflow_apply_record_task_config where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from workflow_apply_record_task_user where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from workflow_apply_record where project_code IN ({{pre.project_code}});\n',1,0,'2026-01-12 17:09:05',2010609175940784129,'2026-06-11 17:31:11',1248084109452902400,'DELETE',NULL,'QUERY_DRIVEN','SELECT DISTINCT project_code, initiation_code FROM (\n   SELECT project_code, initiation_code FROM pt_project WHERE #{project_code}\n   UNION\n   SELECT project_code, initiation_code FROM pur_project WHERE #{project_code}\n) AS combined;'),(2010640327523131394,'mysql_delete_project_and_initiation','MYSQL-删除项目和立项模板','-- CNS 监理相关\ndelete from cns_competent_unit_inspection_record where project_code IN ({{pre.project_code}});\ndelete from cns_completion_acceptance where project_code IN ({{pre.project_code}});\ndelete from cns_completion_application where project_code IN ({{pre.project_code}});\ndelete from cns_construction_unit_check_record where project_code IN ({{pre.project_code}});\ndelete from cns_construction_unit_safe_record where project_code IN ({{pre.project_code}});\ndelete from cns_construction_week_report where project_code IN ({{pre.project_code}});\ndelete from cns_discipline_inspection_record where project_code IN ({{pre.project_code}});\ndelete from cns_project_commencement_record where project_code IN ({{pre.project_code}});\ndelete from cns_proprietor_record where project_code IN ({{pre.project_code}});\ndelete from cns_proprietor_supervise_record where project_code IN ({{pre.project_code}});\ndelete from cns_rectification where project_code IN ({{pre.project_code}});\ndelete from cns_rectification_record where project_code IN ({{pre.project_code}});\ndelete from cns_rectification_verify_record where project_code IN ({{pre.project_code}});\ndelete from cns_supervisor_unit_record where project_code IN ({{pre.project_code}});\n\n-- 保证金\ndelete from margin_guarantee where project_code IN ({{pre.project_code}});\ndelete from margin_guarantee_payment_record where project_code IN ({{pre.project_code}});\ndelete from project_order_payment_record where project_code IN ({{pre.project_code}});\ndelete from project_performance_appraise where project_code IN ({{pre.project_code}});\ndelete from margin_cancellation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\n\n-- PT 招标项目\ndelete from pt_contract_unit where project_code IN ({{pre.project_code}});\ndelete from pt_project where project_code IN ({{pre.project_code}});\ndelete from pt_project_approval_enter where project_code IN ({{pre.project_code}});\ndelete from pt_project_change_info where project_code IN ({{pre.project_code}});\ndelete from pt_project_comment where project_code IN ({{pre.project_code}});\ndelete from pt_project_complain where project_code IN ({{pre.project_code}});\ndelete from pt_project_completion_settlement where project_code IN ({{pre.project_code}});\ndelete from pt_project_contract where project_code IN ({{pre.project_code}});\ndelete from pt_project_contract_payment_plan where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pt_project_contract_unit_member where contract_no IN (SELECT contract_no FROM pt_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pt_project_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_file where project_code IN ({{pre.project_code}});\ndelete from pt_project_investment where project_code IN ({{pre.project_code}});\ndelete from pt_project_invitation where project_code IN ({{pre.project_code}});\ndelete from pt_project_invitation_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_manager_entry_record where project_code IN ({{pre.project_code}});\ndelete from pt_project_member where project_code IN ({{pre.project_code}});\ndelete from pt_project_order where project_code IN ({{pre.project_code}});\ndelete from pt_project_section where project_code IN ({{pre.project_code}});\ndelete from pt_project_state_flow where project_code IN ({{pre.project_code}});\ndelete from pt_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from pt_section_tender_enterprise where project_code IN ({{pre.project_code}});\ndelete from pt_project_additional_file where project_code IN ({{pre.project_code}});\n\n-- PUR 采购项目\ndelete from pur_project where project_code IN ({{pre.project_code}});\ndelete from pur_project_acceptance where project_code IN ({{pre.project_code}});\ndelete from pur_project_change_info where project_code IN ({{pre.project_code}});\ndelete from pur_project_contract where project_code IN ({{pre.project_code}});\ndelete from pur_project_contract_party where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pur_project_contract_payment_plan where contract_id IN (SELECT id FROM pur_project_contract where project_code IN ({{pre.project_code}}));\ndelete from pur_project_enterprise where project_code IN ({{pre.project_code}});\ndelete from pur_project_file where project_code IN ({{pre.project_code}});\ndelete from pur_project_member where project_code IN ({{pre.project_code}});\ndelete from pur_project_order where project_code IN ({{pre.project_code}});\ndelete from pur_project_section where project_code IN ({{pre.project_code}});\ndelete from pur_project_selected_in where project_code IN ({{pre.project_code}});\ndelete from pur_project_settlement where project_code IN ({{pre.project_code}});\ndelete from pur_project_state_flow where project_code IN ({{pre.project_code}});\ndelete from pur_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from pur_project_additional_file where project_code IN ({{pre.project_code}});\n\n-- SYS 系统表\ndelete from sys_todo_item_user where todo_item_id IN (SELECT id FROM sys_todo_item where project_code IN ({{pre.project_code}}));\ndelete from sys_todo_item where project_code IN ({{pre.project_code}});\ndelete from sys_warning_close WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_enterprise_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_personnel_check WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_reply WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_subject_data WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_subject WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_supervision WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_opt_record_attribute WHERE opt_record_id IN (SELECT id FROM sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}})));\ndelete from sys_warning_opt_record WHERE warning_id IN (SELECT id FROM sys_warning_info WHERE project_code IN ({{pre.project_code}}));\ndelete from sys_warning_info where project_code IN ({{pre.project_code}});\n\n-- TR 交易相关\ndelete from tr_project_invitation_letter where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_consult_meeting where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_member where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_result where project_code IN ({{pre.project_code}});\ndelete from tr_project_review_result_detail where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_bid_opening_detail where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_bid_respondent where project_code IN ({{pre.project_code}});\ndelete from tr_project_section_trading_task where project_code IN ({{pre.project_code}});\ndelete from tr_project_trader_info where project_code IN ({{pre.project_code}});\ndelete from tr_project_transaction_exception where project_code IN ({{pre.project_code}});\ndelete from tr_project_transaction_file where project_code IN ({{pre.project_code}});\ndelete from tr_trading_announcement where project_code IN ({{pre.project_code}});\n\n-- 施工考勤\ndelete from pt_project_construction_attendance_month where project_code IN ({{pre.project_code}});\ndelete from pt_project_construction_member where project_code IN ({{pre.project_code}});\ndelete from pt_project_construction_member_attendance where project_code IN ({{pre.project_code}});\ndelete from pt_project_supervisor_member where project_code IN ({{pre.project_code}});\n\n-- 文件模板配置\ndelete from pt_project_file_template_config where project_code IN ({{pre.project_code}});\ndelete from pur_project_file_template_config where project_code IN ({{pre.project_code}});\n\n-- 代理企业申请\ndelete from sys_agency_enterprise_apply where project_code IN ({{pre.project_code}});\n\n-- 停工\ndelete from pt_project_discontinuation where project_code IN ({{pre.project_code}});\ndelete from pur_project_discontinuation where project_code IN ({{pre.project_code}});\n\n-- 会议室预约\ndelete from sys_room_reservation_file where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_file_config where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_snapshot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation_time_slot where room_reservation_id IN (SELECT id FROM sys_room_reservation where project_code IN ({{pre.project_code}}));\ndelete from sys_room_reservation where project_code IN ({{pre.project_code}});\n\n-- 统计\ndelete from stat_project_contract where project_code IN ({{pre.project_code}});\n\n-- 数据权限\ndelete from pt_project_data_scope where project_code IN ({{pre.project_code}});\ndelete from pur_project_data_scope where project_code IN ({{pre.project_code}});\ndelete from pr_project_data_scope where project_code IN ({{pre.project_code}});\n\n-- 快照（按项目编号）\ndelete from pt_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_payment_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_change_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_contract_report_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_order_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_register_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pt_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from pur_project_discontinuation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\n\n-- 工作流（按项目编号）\ndelete from workflow_apply_record_task_config where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from workflow_apply_record_task_user where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.project_code}}));\ndelete from workflow_apply_record where project_code IN ({{pre.project_code}});\n\n-- ============ 以下为立项相关数据（按 initiation_code 删除）============\n\n-- 代理合同 / 邀请（按立项编号）\ndelete from pt_agency_contract_party where contract_id IN (SELECT ac.id FROM pt_agency_contract ac WHERE ac.initiation_code IN ({{pre.initiation_code}}));\ndelete from pt_agency_invitation where initiation_code IN ({{pre.initiation_code}});\ndelete from pur_agency_contract_party where contract_id IN (SELECT ac.id FROM pur_agency_contract ac WHERE ac.initiation_code IN ({{pre.initiation_code}}));\ndelete from pur_agency_invitation where initiation_code IN ({{pre.initiation_code}});\ndelete from pt_agency_contract where initiation_code IN ({{pre.initiation_code}});\ndelete from pur_agency_contract where initiation_code IN ({{pre.initiation_code}});\n\n-- 立项快照（按立项编号）\ndelete from pt_project_initiation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from pur_project_initiation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\n\n-- 立项主表（按立项编号）\ndelete from pt_project_initiation WHERE initiation_code IN ({{pre.initiation_code}});\ndelete from pur_project_initiation WHERE initiation_code IN ({{pre.initiation_code}});\n\n-- 工作流（按立项编号匹配 workflow_apply_record.project_code）\ndelete from workflow_apply_record_task_config where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from workflow_apply_record_task_user where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from workflow_apply_record where project_code IN ({{pre.initiation_code}});',1,0,'2026-01-12 17:09:45',2010609175940784129,'2026-06-12 10:12:02',1248084109452902400,'DELETE',NULL,'QUERY_DRIVEN','SELECT DISTINCT project_code, initiation_code FROM (\n   SELECT project_code, initiation_code FROM pt_project WHERE #{project_code}\n   UNION\n   SELECT project_code, initiation_code FROM pur_project WHERE #{project_code}\n) AS combined;'),(2010641493589975041,'mysql_delete_project_initiation','MYSQL-删除立项模板','-- 代理合同 / 邀请（按立项编号）\ndelete from pt_agency_contract_party where contract_id IN (SELECT ac.id FROM pt_agency_contract ac WHERE ac.initiation_code IN ({{pre.initiation_code}}));\ndelete from pt_agency_invitation where initiation_code IN ({{pre.initiation_code}});\ndelete from pur_agency_contract_party where contract_id IN (SELECT ac.id FROM pur_agency_contract ac WHERE ac.initiation_code IN ({{pre.initiation_code}}));\ndelete from pur_agency_invitation where initiation_code IN ({{pre.initiation_code}});\ndelete from pt_agency_contract where initiation_code IN ({{pre.initiation_code}});\ndelete from pur_agency_contract where initiation_code IN ({{pre.initiation_code}});\n\n-- 立项快照（按立项编号）\ndelete from pt_project_initiation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from pur_project_initiation_snapshot where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\n\n-- 立项主表（按立项编号）\ndelete from pt_project_initiation WHERE initiation_code IN ({{pre.initiation_code}});\ndelete from pur_project_initiation WHERE initiation_code IN ({{pre.initiation_code}});\n\n-- 工作流（按立项编号匹配 workflow_apply_record.project_code）\ndelete from workflow_apply_record_task_config where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from workflow_apply_record_task_user where workflow_apply_record_id IN (SELECT id FROM workflow_apply_record where project_code IN ({{pre.initiation_code}}));\ndelete from workflow_apply_record where project_code IN ({{pre.initiation_code}});',1,0,'2026-01-12 17:14:23',2010609175940784129,'2026-06-12 10:26:09',1248084109452902400,'DELETE',NULL,'QUERY_DRIVEN','SELECT DISTINCT initiation_code FROM (\n   SELECT initiation_code FROM pt_project_initiation WHERE #{initiation_code}\n   UNION\n   SELECT initiation_code FROM pur_project_initiation WHERE #{initiation_code}\n) AS combined;'),(2010641614989910017,'mysql_delete_warning','MYSQL-删除预警数据模板','-- 预警关联明细（按 warning_id）\ndelete from sys_warning_close WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_enterprise_check WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_personnel_check WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_info_report_record WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_reply WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_subject_data WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_subject WHERE warning_id IN ({{pre.id}});\ndelete from sys_warning_supervision WHERE warning_id IN ({{pre.id}});\n\n-- 预警操作记录（先删属性，再删主记录）\ndelete from sys_warning_opt_record_attribute WHERE opt_record_id IN (SELECT id FROM sys_warning_opt_record WHERE warning_id IN ({{pre.id}}));\ndelete from sys_warning_opt_record WHERE warning_id IN ({{pre.id}});\n\n-- 预警主表\ndelete from sys_warning_info WHERE id IN ({{pre.id}});',1,0,'2026-01-12 17:14:52',2010609175940784129,'2026-06-12 10:36:31',1248084109452902400,'DELETE',NULL,'QUERY_DRIVEN','SELECT id FROM sys_warning_info WHERE #{id};'),(2051839898440253442,'mysql_update_project_transaction_mode','MYSQL-工程交易方式更新模板','UPDATE pt_project\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_section\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_initiation\nSET contract_type = #{transaction_mode}\nWHERE initiation_code = (SELECT initiation_code FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_completion_settlement\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_register_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.contractType\', #{transaction_mode}),\n    \'$.contractTypeName\', #{transaction_mode_name}\n)\nWHERE project_id = (SELECT id FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_register_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"contractType\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractType\')), \'\"\'),\n        CONCAT(\'\"contractType\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"contractTypeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractTypeName\')), \'\"\'),\n    CONCAT(\'\"contractTypeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE project_id = (SELECT id FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_change_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.contractType\', #{transaction_mode}),\n    \'$.contractTypeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_change_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"contractType\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractType\')), \'\"\'),\n        CONCAT(\'\"contractType\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"contractTypeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractTypeName\')), \'\"\'),\n    CONCAT(\'\"contractTypeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_contract_report_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.contractType\', #{transaction_mode}),\n    \'$.contractTypeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_contract_report_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"contractType\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractType\')), \'\"\'),\n        CONCAT(\'\"contractType\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"contractTypeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractTypeName\')), \'\"\'),\n    CONCAT(\'\"contractTypeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_payment_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.contractType\', #{transaction_mode}),\n    \'$.contractTypeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_payment_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"contractType\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractType\')), \'\"\'),\n        CONCAT(\'\"contractType\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"contractTypeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].contractTypeName\')), \'\"\'),\n    CONCAT(\'\"contractTypeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_payment_approval\')\n  AND is_delete = 0;\n	\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE stat_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;',1,0,'2026-05-06 09:42:08',1248084109452902400,'2026-05-06 10:48:41',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2051856499570970625,'mysql_update_purchase_transaction_mode','MYSQL-采购交易方式更新模板','UPDATE pur_project\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_section\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_settlement\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_initiation\nSET plan_trading_mode = #{transaction_mode}\nWHERE initiation_code = (SELECT initiation_code FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_register_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.transactionMode\', #{transaction_mode}),\n    \'$.transactionModeName\', #{transaction_mode_name}\n)\nWHERE project_id = (SELECT id FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_register_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionMode\')), \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionModeName\')), \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE project_id = (SELECT id FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_initiation_snapshot\nSET project_initiation_data = JSON_SET(project_initiation_data, \'$.planTradingMode\', #{transaction_mode})\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_initiation_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_change_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.transactionMode\', #{transaction_mode}),\n    \'$.transactionModeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_change_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionMode\')), \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionModeName\')), \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_contract_report_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.transactionMode\', #{transaction_mode}),\n    \'$.transactionModeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_contract_report_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionMode\')), \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionModeName\')), \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_order_snapshot\nSET project_data = JSON_SET(\n    JSON_SET(project_data, \'$.transactionMode\', #{transaction_mode}),\n    \'$.transactionModeName\', #{transaction_mode_name}\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_order_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionMode\')), \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', JSON_UNQUOTE(JSON_EXTRACT(project_section_data, \'$[0].transactionModeName\')), \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_payment_approval\')\n  AND is_delete = 0;\n	\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pr_project_entry_transaction_process\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE stat_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;',1,0,'2026-05-06 10:48:06',1248084109452902400,'2026-05-06 10:49:05',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2052668912461082625,'mysql_update_contract_no','MYSQL-合同编号更新模板','UPDATE cns_completion_acceptance\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE cns_completion_application\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE margin_guarantee\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE margin_guarantee_payment_record\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pr_project_entry_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE project_order_payment_record\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE project_performance_appraise\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_agency_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_change_info\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_completion_settlement\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_contract_payment_plan\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_contract_unit_member\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_order\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pt_project_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_agency_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_project_acceptance\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_project_change_info\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_project_order\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_project_settlement\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE pur_project_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};\n\nUPDATE stat_project_contract\nSET contract_no = #{new_contract_no}\nWHERE contract_no = #{old_contract_no};',1,0,'2026-05-08 16:36:20',1248084109452902400,'2026-05-08 17:12:41',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2053745794505961473,'mysql_update_purProjectTradingState','MYSQL-更新采购项目推送状态(单个更新)','UPDATE pur_project \nSET trading_state = #{trading_state},trading_push_date_time = NOW()\nWHERE\n	project_code = #{project_code}\n	AND is_delete = 0;\n	\nUPDATE pur_project_section \nSET section_state = 2 \nWHERE\n	project_code = #{project_code};\n	\nINSERT INTO pur_project_state_flow ( id, project_code, project_name, section_no, section_name, state_type, state_value, state_flow_time, remark, state, is_delete, create_date_time, create_name, modify_date_time, modify_name ) SELECT\n	( SELECT IFNULL( MAX( id ), 0 ) + 5 FROM pur_project_state_flow ),\n	project_code,\n	project_name,\n	section_no,\n	section_name,\n	\'sectionState\',\n	\'2\',\n	NOW(),\n	NULL,\n	1,\n	0,\n	NOW(),\n	\'system\',\n	NOW(),\n	\'system\' \nFROM\n	pur_project_section \nWHERE\n	project_code = #{project_code};',1,0,'2026-05-11 15:55:29',1248084109452902400,'2026-05-14 09:39:58',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2054490120991207425,'mysql_update_ptProjectTradingState','MYSQL-更新工程项目推送状态(单个更新)','UPDATE pt_project \nSET trading_state = #{trading_state}, trading_push_date_time = NOW() \nWHERE project_code = #{project_code} AND is_delete = 0;\n\nUPDATE pt_project_section \nSET section_state = 2 \nWHERE project_code = #{project_code};\n\nINSERT INTO pt_project_state_flow (\n    id,\n    project_code,\n    project_name,\n    section_no,\n    section_name,\n    state_type,\n    state_value,\n    state_flow_time,\n    remark,\n    state,\n    is_delete,\n    create_date_time,\n    create_name,\n    modify_date_time,\n    modify_name\n) \nSELECT\n    (SELECT IFNULL(MAX(id), 0) + 5 FROM pt_project_state_flow),\n    project_code,\n    project_name,\n    section_no,\n    section_name,\n    \'sectionState\',\n    \'2\',\n    NOW(),\n    NULL,\n    1,\n    0,\n    NOW(),\n    \'system\',\n    NOW(),\n    \'system\' \nFROM pt_project_section \nWHERE project_code = #{project_code};',1,0,'2026-05-13 17:13:10',1248084109452902400,'2026-05-14 09:40:11',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2055121531423092737,'kingbase_update_project_transaction_mode','kingbase-工程交易方式更新模板','UPDATE pt_project\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_section\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_initiation\nSET contract_type = #{transaction_mode}\nWHERE initiation_code = (SELECT initiation_code FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_completion_settlement\nSET contract_type = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pt_project_register_snapshot\nSET project_data = jsonb_set(\n        jsonb_set(project_data::jsonb, \'{contractType}\', to_jsonb(#{transaction_mode})),\n        \'{contractTypeName}\', to_jsonb(#{transaction_mode_name})\n)\nWHERE project_id = (SELECT id FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_register_snapshot\nSET project_section_data = REPLACE(\n        REPLACE(\n                project_section_data,\n                \'\"contractType\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractType\') || \'\"\',\n                \'\"contractType\":\"\' || #{transaction_mode} || \'\"\'\n        ),\n        \'\"contractTypeName\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractTypeName\') || \'\"\',\n        \'\"contractTypeName\":\"\' || #{transaction_mode_name} || \'\"\'\n                           )\nWHERE project_id = (SELECT id FROM pt_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pt_project_change_snapshot\nSET project_data = jsonb_set(\n        jsonb_set(project_data::jsonb, \'{contractType}\', to_jsonb(#{transaction_mode})),\n        \'{contractTypeName}\', to_jsonb(#{transaction_mode_name})\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_change_snapshot\nSET project_section_data = REPLACE(\n        REPLACE(\n                project_section_data,\n                \'\"contractType\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractType\') || \'\"\',\n                \'\"contractType\":\"\' || #{transaction_mode} || \'\"\'\n        ),\n        \'\"contractTypeName\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractTypeName\') || \'\"\',\n        \'\"contractTypeName\":\"\' || #{transaction_mode_name} || \'\"\'\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_contract_report_snapshot\nSET project_data = jsonb_set(\n        jsonb_set(project_data::jsonb, \'{contractType}\', to_jsonb(#{transaction_mode})),\n        \'{contractTypeName}\', to_jsonb(#{transaction_mode_name})\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_contract_report_snapshot\nSET project_section_data = REPLACE(\n        REPLACE(\n                project_section_data,\n                \'\"contractType\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractType\') || \'\"\',\n                \'\"contractType\":\"\' || #{transaction_mode} || \'\"\'\n        ),\n        \'\"contractTypeName\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractTypeName\') || \'\"\',\n        \'\"contractTypeName\":\"\' || #{transaction_mode_name} || \'\"\'\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_payment_snapshot\nSET project_data = jsonb_set(\n        jsonb_set(project_data::jsonb, \'{contractType}\', to_jsonb(#{transaction_mode})),\n        \'{contractTypeName}\', to_jsonb(#{transaction_mode_name})\n)\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE pt_project_payment_snapshot\nSET project_section_data = REPLACE(\n        REPLACE(\n                project_section_data,\n                \'\"contractType\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractType\') || \'\"\',\n                \'\"contractType\":\"\' || #{transaction_mode} || \'\"\'\n        ),\n        \'\"contractTypeName\":\"\' || (project_section_data::jsonb -> 0 ->> \'contractTypeName\') || \'\"\',\n        \'\"contractTypeName\":\"\' || #{transaction_mode_name} || \'\"\'\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE stat_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n',1,0,'2026-05-15 11:02:10',1248084109452902400,'2026-05-15 11:02:10',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2055169645064417282,'kingbase_update_purchase_transaction_mode','kingbase-采购交易方式更新模板','UPDATE pur_project\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_section\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_settlement\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pur_project_initiation\nSET plan_trading_mode = #{transaction_mode}\nWHERE initiation_code = (SELECT initiation_code FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_register_snapshot\nSET project_data = jsonb_set(\n    jsonb_set(project_data::jsonb, \'{transactionMode}\', to_jsonb(#{transaction_mode}::text)),\n    \'{transactionModeName}\', to_jsonb(#{transaction_mode_name}::text)\n)::text\nWHERE project_id = (SELECT id FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_register_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', project_section_data::jsonb->0->>\'transactionMode\', \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', project_section_data::jsonb->0->>\'transactionModeName\', \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n                           )\nWHERE project_id = (SELECT id FROM pur_project WHERE project_code = #{project_code} AND is_delete = 0)\n  AND is_delete = 0;\n\nUPDATE pur_project_initiation_snapshot\nSET project_initiation_data = jsonb_set(project_initiation_data::jsonb, \'{planTradingMode}\', to_jsonb(#{transaction_mode}::text))::text\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_initiation_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_change_snapshot\nSET project_data = jsonb_set(\n    jsonb_set(project_data::jsonb, \'{transactionMode}\', to_jsonb(#{transaction_mode}::text)),\n    \'{transactionModeName}\', to_jsonb(#{transaction_mode_name}::text)\n)::text\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_change_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', project_section_data::jsonb->0->>\'transactionMode\', \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', project_section_data::jsonb->0->>\'transactionModeName\', \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_change_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_contract_report_snapshot\nSET project_data = jsonb_set(\n    jsonb_set(project_data::jsonb, \'{transactionMode}\', to_jsonb(#{transaction_mode}::text)),\n    \'{transactionModeName}\', to_jsonb(#{transaction_mode_name}::text)\n)::text\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_contract_report_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\', project_section_data::jsonb->>\'transactionMode\'),\n        CONCAT(\'\"transactionMode\":\', #{transaction_mode})\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', project_section_data::jsonb->>\'transactionModeName\', \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_contract_report_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_order_snapshot\nSET project_data = jsonb_set(\n    jsonb_set(project_data::jsonb, \'{transactionMode}\', to_jsonb(#{transaction_mode}::text)),\n    \'{transactionModeName}\', to_jsonb(#{transaction_mode_name}::text)\n)::text\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE pur_project_order_snapshot\nSET project_section_data = REPLACE(\n    REPLACE(\n        project_section_data,\n        CONCAT(\'\"transactionMode\":\"\', project_section_data::jsonb->>\'transactionMode\', \'\"\'),\n        CONCAT(\'\"transactionMode\":\"\', #{transaction_mode}, \'\"\')\n    ),\n    CONCAT(\'\"transactionModeName\":\"\', project_section_data::jsonb->>\'transactionModeName\', \'\"\'),\n    CONCAT(\'\"transactionModeName\":\"\', #{transaction_mode_name}, \'\"\')\n                           )\nWHERE workflow_apply_record_id IN (SELECT id FROM workflow_apply_record WHERE project_code = #{project_code} AND biz_type = \'purchase_project_payment_approval\')\n  AND is_delete = 0;\n\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE pr_project_entry_transaction_process\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_section_bid_opening_detail\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE tr_project_trader_info\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n\nUPDATE stat_project_contract\nSET transaction_mode = #{transaction_mode}\nWHERE project_code = #{project_code}\n  AND is_delete = 0;\n',1,0,'2026-05-15 14:13:21',1248084109452902400,'2026-05-15 18:32:46',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2055242676864479234,'testmuban','测试模板','select * FROM pt_project where id = #{id};',1,1,'2026-05-15 19:03:33',1248084109452902400,'2026-05-15 19:10:47',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2056772125342756866,'mysql_update_contract_name','MYSQL-工程采购合同名称更新模板','UPDATE cns_completion_acceptance\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE cns_completion_application\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE margin_guarantee\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE margin_guarantee_payment_record\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pr_project_entry_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE project_order_payment_record\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE project_performance_appraise\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pt_agency_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pt_project_change_info\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pt_project_completion_settlement\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pt_project_order\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pt_project_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_agency_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_project_acceptance\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_project_change_info\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_project_order\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_project_settlement\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE pur_project_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};\n\nUPDATE stat_project_contract\nSET contract_name = #{contract_name}\nWHERE contract_no = #{contract_no};',1,0,'2026-05-20 00:21:02',1248084109452902400,'2026-05-20 01:54:29',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2057279752799711233,'mysql_finish_todo_item','MYSQL-完成待办事项',' UPDATE sys_todo_item ti\n INNER JOIN workflow_apply_record war ON ti.biz_id = war.id\n SET ti.todo_state = #{todo_state},\n     ti.finish_date_time = NOW()\n WHERE war.workflow_state = #{workflow_state}\n   AND ti.todo_state = 0\n   AND ti.is_delete = 0\n   AND war.is_delete = 0;',1,0,'2026-05-21 09:58:10',1248084109452902400,'2026-05-21 10:01:57',1248084109452902400,'UPDATE',NULL,'CUSTOM',NULL),(2069720587584667650,'mysql_delete_announcement','MYSQL-删除公告(单个)','delete from tr_trading_announcement where id = #{id};',1,0,'2026-06-24 17:53:36',1248084109452902400,'2026-06-24 17:53:36',1248084109452902400,'DELETE',NULL,'CUSTOM',NULL);
/*!40000 ALTER TABLE `sys_work_order_template` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `sys_work_order_template_field`
--

LOCK TABLES `sys_work_order_template_field` WRITE;
/*!40000 ALTER TABLE `sys_work_order_template_field` DISABLE KEYS */;
INSERT INTO `sys_work_order_template_field` VALUES (2010642233280651266,2010640159969075201,'project_code','项目编号',1,0,'2026-01-12 17:17:19',2010609175940784129,'2026-05-06 11:27:49',1248084109452902400,'WHERE','STRING','project_code IN ({values})',0,NULL,1),(2010642440261165058,2010640327523131394,'project_code','项目编号',1,0,'2026-01-12 17:18:08',2010609175940784129,'2026-06-16 14:47:37',1248084109452902400,'WHERE','STRING','project_code IN ({values})',0,NULL,1),(2010642541666852866,2010640327523131394,'initiation_code','立项编码',1,0,'2026-01-12 17:18:33',2010609175940784129,'2026-01-12 17:18:33',2010609175940784129,'WHERE','STRING','initiation_code IN ({values})',0,NULL,0),(2010642671233097729,2010641493589975041,'initiation_code','立项编码',1,0,'2026-01-12 17:19:03',2010609175940784129,'2026-05-06 11:28:13',1248084109452902400,'WHERE','STRING','initiation_code IN ({values})',0,NULL,1),(2010642920060182530,2010641614989910017,'id','预警 Id',1,0,'2026-01-12 17:20:03',2010609175940784129,'2026-06-12 10:35:54',1248084109452902400,'WHERE','STRING','id IN ({values})',0,NULL,1),(2010642957427236865,2010641614989910017,'warning_item','预警事项',1,0,'2026-01-12 17:20:12',2010609175940784129,'2026-01-12 17:20:12',2010609175940784129,'WHERE','STRING','warning_item IN ({values})',0,NULL,0),(2010643030311657474,2010641614989910017,'project_code','项目编号',1,0,'2026-01-12 17:20:29',2010609175940784129,'2026-06-16 14:46:47',1248084109452902400,'WHERE','STRING','project_code IN ({values})',0,NULL,0),(2051841399950753793,2051839898440253442,'transaction_mode','交易方式',1,0,'2026-05-06 09:48:06',1248084109452902400,'2026-05-06 09:55:32',1248084109452902400,'SET','NUMBER','',1,NULL,1),(2051841596315484161,2051839898440253442,'project_code','项目编码',1,0,'2026-05-06 09:48:53',1248084109452902400,'2026-05-06 09:55:38',1248084109452902400,'WHERE','STRING','',2,NULL,1),(2051848505663754242,2051839898440253442,'transaction_mode_name','交易方式名称',1,0,'2026-05-06 10:16:20',1248084109452902400,'2026-05-06 10:21:39',1248084109452902400,'SET','STRING',NULL,3,NULL,1),(2051857243903033344,2051856499570970625,'transaction_mode','交易方式',1,0,'2026-05-06 09:48:06',1248084109452902400,'2026-05-06 09:55:32',1248084109452902400,'SET','NUMBER',NULL,1,NULL,1),(2051857243903033345,2051856499570970625,'project_code','项目编码',1,0,'2026-05-06 10:15:36',1248084109452902400,'2026-05-06 10:53:06',1248084109452902400,'WHERE','STRING',NULL,2,NULL,1),(2051857243903033346,2051856499570970625,'transaction_mode_name','交易方式名称',1,0,'2026-05-06 10:16:20',1248084109452902400,'2026-05-06 10:21:39',1248084109452902400,'SET','STRING',NULL,3,NULL,1),(2052669077213343746,2052668912461082625,'old_contract_no','旧合同编号',1,0,'2026-05-08 16:36:59',1248084109452902400,'2026-05-20 00:31:08',1248084109452902400,'WHERE','STRING',NULL,1,NULL,1),(2052669139284848642,2052668912461082625,'new_contract_no','新合同编号',1,0,'2026-05-08 16:37:14',1248084109452902400,'2026-05-08 16:37:14',1248084109452902400,'SET','STRING',NULL,2,NULL,1),(2053746059657277441,2053745794505961473,'project_code','项目编码',1,0,'2026-05-11 15:56:32',1248084109452902400,'2026-05-13 09:25:39',1248084109452902400,'WHERE','STRING','',0,NULL,1),(2053748318680051714,2053745794505961473,'trading_state','交易状态',1,0,'2026-05-11 16:05:31',1248084109452902400,'2026-05-12 02:54:26',1248084109452902400,'SET','NUMBER',NULL,0,'1',1),(2054491180011024386,2054490120991207425,'project_code','项目编码',1,0,'2026-05-13 17:17:23',1248084109452902400,'2026-05-13 17:17:23',1248084109452902400,'WHERE','STRING',NULL,0,NULL,1),(2054491450375860226,2054490120991207425,'trading_state','交易状态',1,0,'2026-05-13 17:18:27',1248084109452902400,'2026-05-13 22:14:43',1248084109452902400,'SET','NUMBER',NULL,0,'1',1),(2055121751070404609,2055121531423092737,'transaction_mode','交易方式',1,0,'2026-05-15 11:03:02',1248084109452902400,'2026-05-15 11:03:02',1248084109452902400,'SET','NUMBER',NULL,1,NULL,1),(2055121841709314049,2055121531423092737,'project_code','项目编码',1,0,'2026-05-15 11:03:24',1248084109452902400,'2026-05-15 11:03:24',1248084109452902400,'WHERE','STRING',NULL,2,NULL,1),(2055121929173135362,2055121531423092737,'transaction_mode_name','交易方式名称',1,0,'2026-05-15 11:03:45',1248084109452902400,'2026-05-15 11:03:45',1248084109452902400,'SET','STRING',NULL,3,NULL,1),(2055170425276264450,2055169645064417282,'transaction_mode','交易方式',1,0,'2026-05-15 14:16:27',1248084109452902400,'2026-05-15 14:16:27',1248084109452902400,'SET','NUMBER',NULL,1,NULL,1),(2055170560374796290,2055169645064417282,'project_code','项目编码',1,0,'2026-05-15 14:16:59',1248084109452902400,'2026-05-15 18:55:17',1248084109452902400,'WHERE','STRING','',2,NULL,1),(2055170691362910210,2055169645064417282,'transaction_mode_name','交易方式名称',1,0,'2026-05-15 14:17:31',1248084109452902400,'2026-05-15 14:17:31',1248084109452902400,'SET','STRING',NULL,3,NULL,1),(2055242765607563266,2055242676864479234,'id','id',1,0,'2026-05-15 19:03:55',1248084109452902400,'2026-05-15 19:10:03',1248084109452902400,'WHERE','STRING','',0,NULL,0),(2055243010076766210,2055242676864479234,'value','zhi',1,0,'2026-05-15 19:04:53',1248084109452902400,'2026-05-15 19:04:53',1248084109452902400,'SET','STRING',NULL,0,'1',1),(2056772366213246977,2056772125342756866,'contract_no','合同编号',1,0,'2026-05-20 00:22:00',1248084109452902400,'2026-05-20 00:22:00',1248084109452902400,'WHERE','STRING',NULL,1,NULL,1),(2056772617963761666,2056772125342756866,'contract_name','合同名称',1,0,'2026-05-20 00:23:00',1248084109452902400,'2026-05-20 00:23:00',1248084109452902400,'SET','STRING',NULL,0,NULL,1),(2057279867685892097,2057279752799711233,'todo_state','待办状态（0：未完成，1：已完成）',1,0,'2026-05-21 09:58:38',1248084109452902400,'2026-05-21 09:58:38',1248084109452902400,'SET','NUMBER',NULL,1,NULL,1),(2057279930915024897,2057279752799711233,'workflow_state','审批流状态(1:审批中，2:审批成功，3:审批失败，4:已取消)',1,0,'2026-05-21 09:58:53',1248084109452902400,'2026-05-21 10:02:07',1248084109452902400,'WHERE','NUMBER',NULL,2,NULL,1),(2069720716416909313,2069720587584667650,'id','主键id',1,0,'2026-06-24 17:54:07',1248084109452902400,'2026-06-24 17:54:07',1248084109452902400,'WHERE','STRING',NULL,0,NULL,1);
/*!40000 ALTER TABLE `sys_work_order_template_field` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_auth_page_asset`
--

LOCK TABLES `tenant_auth_page_asset` WRITE;
/*!40000 ALTER TABLE `tenant_auth_page_asset` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_auth_page_asset` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_auth_page_profile`
--

LOCK TABLES `tenant_auth_page_profile` WRITE;
/*!40000 ALTER TABLE `tenant_auth_page_profile` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_auth_page_profile` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_auth_page_revision`
--

LOCK TABLES `tenant_auth_page_revision` WRITE;
/*!40000 ALTER TABLE `tenant_auth_page_revision` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_auth_page_revision` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_email_config`
--

LOCK TABLES `tenant_email_config` WRITE;
/*!40000 ALTER TABLE `tenant_email_config` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_email_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_flow_definition`
--

LOCK TABLES `tenant_flow_definition` WRITE;
/*!40000 ALTER TABLE `tenant_flow_definition` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_flow_definition` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_flow_edge`
--

LOCK TABLES `tenant_flow_edge` WRITE;
/*!40000 ALTER TABLE `tenant_flow_edge` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_flow_edge` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_flow_execution`
--

LOCK TABLES `tenant_flow_execution` WRITE;
/*!40000 ALTER TABLE `tenant_flow_execution` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_flow_execution` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_flow_group`
--

LOCK TABLES `tenant_flow_group` WRITE;
/*!40000 ALTER TABLE `tenant_flow_group` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_flow_group` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_flow_selection`
--

LOCK TABLES `tenant_flow_selection` WRITE;
/*!40000 ALTER TABLE `tenant_flow_selection` DISABLE KEYS */;
INSERT INTO `tenant_flow_selection` VALUES (15,'master','browser','INHERIT_DEFAULT',NULL,0,0,'2026-09-07 08:47:51'),(30,'master','direct-grant','INHERIT_DEFAULT',NULL,0,0,'2026-09-07 08:47:51'),(45,'master','social-login','INHERIT_DEFAULT',NULL,0,0,'2026-09-07 08:47:51'),(60,'master','oauth2-client-login','INHERIT_DEFAULT',NULL,0,0,'2026-09-07 08:47:51'),(75,'master','oidc-client-login','INHERIT_DEFAULT',NULL,0,0,'2026-09-07 08:47:51');
/*!40000 ALTER TABLE `tenant_flow_selection` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_info`
--

LOCK TABLES `tenant_info` WRITE;
/*!40000 ALTER TABLE `tenant_info` DISABLE KEYS */;
INSERT INTO `tenant_info` VALUES (1,'master','管理员租户','http://localhost:3000/login?tenantId=master',NULL,NULL,NULL,NULL,NULL,1,'2023-05-04 15:41:22','2023-05-04 15:41:24');
/*!40000 ALTER TABLE `tenant_info` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_interaction_frontend`
--

LOCK TABLES `tenant_interaction_frontend` WRITE;
/*!40000 ALTER TABLE `tenant_interaction_frontend` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_interaction_frontend` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_login_policy`
--

LOCK TABLES `tenant_login_policy` WRITE;
/*!40000 ALTER TABLE `tenant_login_policy` DISABLE KEYS */;
INSERT INTO `tenant_login_policy` VALUES (15,'master','SELF_SERVICE','password,passkey','password','master',0,'email',0,0,1,1,2,'2026-09-07 08:47:17','2026-09-17 08:25:51',0,0);
/*!40000 ALTER TABLE `tenant_login_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_passkey_config`
--

LOCK TABLES `tenant_passkey_config` WRITE;
/*!40000 ALTER TABLE `tenant_passkey_config` DISABLE KEYS */;
INSERT INTO `tenant_passkey_config` VALUES (1,'master',1,'localhost','http://localhost:3000',1,'2026-09-18 01:54:21','2026-09-18 08:31:17',NULL,NULL);
/*!40000 ALTER TABLE `tenant_passkey_config` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `tenant_sso_policy`
--

LOCK TABLES `tenant_sso_policy` WRITE;
/*!40000 ALTER TABLE `tenant_sso_policy` DISABLE KEYS */;
/*!40000 ALTER TABLE `tenant_sso_policy` ENABLE KEYS */;
UNLOCK TABLES;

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
-- Dumping data for table `undo_log`
--

LOCK TABLES `undo_log` WRITE;
/*!40000 ALTER TABLE `undo_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `undo_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Dumping events for database 'apollo_admin'
--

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
