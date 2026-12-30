-- =============================================================
-- 接口参数校验规则表 micro-validate-ddl.sql（自 micro-form 规则域迁出）
-- 需手动执行建表；数据从 mdm_form_rule* 迁移后，再执行尾部注释中的删表语句
-- =============================================================

-- 1. 校验规则主表：api_method + api_uri 唯一定位一条规则（uk_method_uri 含 deleted，
--    逻辑删除释放唯一槽位，参照 flowable_callback_config 约定）
CREATE TABLE IF NOT EXISTS `validate_rule` (
    `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
    `form_rule_code` varchar(64) DEFAULT NULL COMMENT '表单校验规则编码',
    `form_rule_name` varchar(255) DEFAULT NULL COMMENT '表单校验规则名称',
    `api_method` varchar(16) NOT NULL COMMENT 'API 方法',
    `api_uri` varchar(255) NOT NULL COMMENT 'API 路径',
    `tenant_code` varchar(31) DEFAULT NULL COMMENT '租户编码',
    `sort` int DEFAULT 0 COMMENT '排序',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by` varchar(31) DEFAULT NULL COMMENT '创建人',
    `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_by` varchar(31) DEFAULT NULL COMMENT '修改人',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `version` int DEFAULT 1 COMMENT '乐观锁',
    `deleted` varchar(24) NOT NULL DEFAULT '0' COMMENT '逻辑删除 0=未删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_method_uri` (`api_method`, `api_uri`, `deleted`),
    KEY `idx_form_rule_code` (`form_rule_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='接口校验规则';

-- 2. 校验项表：field_code 为 JSONPath 表达式
CREATE TABLE IF NOT EXISTS `validate_rule_field` (
    `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
    `form_rule_code` varchar(64) NOT NULL COMMENT '表单校验规则编码',
    `field_code` varchar(255) DEFAULT NULL COMMENT '字段编码（JSONPath）',
    `field_name` varchar(255) DEFAULT NULL COMMENT '字段名称',
    `tenant_code` varchar(31) DEFAULT NULL COMMENT '租户编码',
    `sort` int DEFAULT 0 COMMENT '排序',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by` varchar(31) DEFAULT NULL COMMENT '创建人',
    `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_by` varchar(31) DEFAULT NULL COMMENT '修改人',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `version` int DEFAULT 1 COMMENT '乐观锁',
    `deleted` varchar(24) NOT NULL DEFAULT '0' COMMENT '逻辑删除 0=未删除',
    PRIMARY KEY (`id`),
    KEY `idx_form_rule_code` (`form_rule_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='接口校验规则-校验项';

-- 3. 校验项验证器配置表：validator_pattern/validator_function 优先级低于模板表回填（IFNULL）
CREATE TABLE IF NOT EXISTS `validate_rule_field_validator` (
    `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
    `form_rule_code` varchar(64) NOT NULL COMMENT '表单校验规则编码',
    `field_code` varchar(255) DEFAULT NULL COMMENT '字段编码（JSONPath）',
    `validator_type` varchar(64) DEFAULT NULL COMMENT '验证器类型',
    `validator_pattern` varchar(512) DEFAULT NULL COMMENT '验证匹配器',
    `validator_function` text COMMENT '验证函数（JS）',
    `template_code` varchar(64) DEFAULT NULL COMMENT '模板编码',
    `msg_template` varchar(255) DEFAULT NULL COMMENT '验证消息模板',
    `tenant_code` varchar(31) DEFAULT NULL COMMENT '租户编码',
    `sort` int DEFAULT 0 COMMENT '排序',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by` varchar(31) DEFAULT NULL COMMENT '创建人',
    `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_by` varchar(31) DEFAULT NULL COMMENT '修改人',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `version` int DEFAULT 1 COMMENT '乐观锁',
    `deleted` varchar(24) NOT NULL DEFAULT '0' COMMENT '逻辑删除 0=未删除',
    PRIMARY KEY (`id`),
    KEY `idx_form_rule_code` (`form_rule_code`),
    KEY `idx_template_code` (`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='接口校验规则-验证器';

-- 4. 验证器模板库表：template_code 关联校验项验证器配置
CREATE TABLE IF NOT EXISTS `validate_validator_template` (
    `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
    `template_code` varchar(64) DEFAULT NULL COMMENT '模板编码',
    `template_name` varchar(255) DEFAULT NULL COMMENT '模板名称',
    `validator_pattern` varchar(512) DEFAULT NULL COMMENT '表单校验正则',
    `validator_function` text COMMENT '表单验证函数（JS）',
    `tenant_code` varchar(31) DEFAULT NULL COMMENT '租户编码',
    `sort` int DEFAULT 0 COMMENT '排序',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by` varchar(31) DEFAULT NULL COMMENT '创建人',
    `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_by` varchar(31) DEFAULT NULL COMMENT '修改人',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `version` int DEFAULT 1 COMMENT '乐观锁',
    `deleted` varchar(24) NOT NULL DEFAULT '0' COMMENT '逻辑删除 0=未删除',
    PRIMARY KEY (`id`),
    KEY `idx_template_code` (`template_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='接口校验规则-模板';

-- =============================================================
-- 旧表清理（数据迁移完成后人工执行）：
-- DROP TABLE IF EXISTS `mdm_form_rule`;
-- DROP TABLE IF EXISTS `mdm_form_rule_field`;
-- DROP TABLE IF EXISTS `mdm_form_rule_field_validator`;
-- DROP TABLE IF EXISTS `mdm_form_rule_validator_template`;
-- =============================================================
