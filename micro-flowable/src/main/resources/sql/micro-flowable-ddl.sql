-- =====================================================================
-- micro-flowable 设计态改造脚本（流程主表 + 版本表模型）
-- 说明：
--   1. 新建表 2 张：flowable_process / flowable_process_version
--   2. 存量表改造 1 张：flowable_node_config（ALTER 语句，见下）
--   3. flowable_category / flowable_apply / flowable_approval / flowable_error_log
--      四表不在本脚本范围，沿用存量定义
--   4. 存量数据迁移（flowable_process_design 拆表）见文件末尾
--   5. 公共字段（id/sort/create_time/create_by/update_time/update_by/remark/version/deleted）
--      与 BaseEntity 对齐；deleted 为数值软删除标记，0=未删除，唯一索引均含 deleted
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 流程主表（一条流程一行，名称唯一持有处）
-- ---------------------------------------------------------------------
CREATE TABLE `flowable_process` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'ID',

  -- 业务字段

  `process_code` varchar(64) NOT NULL COMMENT '流程编码（唯一，引擎 definition key）',
  `process_name` varchar(127) NOT NULL COMMENT '流程名称',
  `category` varchar(64) DEFAULT NULL COMMENT '分类编码（flowable_category.category_code）',
  `tenant_code` varchar(24) DEFAULT NULL COMMENT '租户编码',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_by` varchar(31) NOT NULL DEFAULT 'nobody' COMMENT '创建人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by` varchar(31) NOT NULL DEFAULT 'nobody' COMMENT '创建人',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `version` int NOT NULL DEFAULT '0' COMMENT '版本号',
  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '软删除标记',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_process_code` (`process_code`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程主表';

-- ---------------------------------------------------------------------
-- 2. 流程版本表（一行一个版本；草稿 = 最大已占用版本号 + 1，初始草稿 = 1；
--    发布仅翻转状态 DRAFT -> DEPLOYED；deploy_id/proc_def_id 回写本版本行）
-- ---------------------------------------------------------------------
CREATE TABLE `flowable_process_version` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'ID',

  -- 业务字段

  `process_code` varchar(64) NOT NULL COMMENT '流程编码',
  `process_version` int NOT NULL COMMENT '版本号，草稿=最大已占用版本号+1（初始=1）',
  `status` varchar(24) NOT NULL COMMENT '状态：DRAFT/DEPLOYED/DISABLED',
  `xml_content` text DEFAULT NULL COMMENT 'BPMN XML 快照',
  `form_key` varchar(64) DEFAULT NULL COMMENT '关联表单 key',
  `deploy_id` varchar(64) DEFAULT NULL COMMENT '引擎部署 ID（部署成功回写）',
  `proc_def_id` varchar(64) DEFAULT NULL COMMENT '引擎流程定义 ID（部署成功回写）',
  `tenant_code` varchar(24) DEFAULT NULL COMMENT '租户编码',
  `sort` int NOT NULL DEFAULT '0' COMMENT '排序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_by` varchar(31) NOT NULL DEFAULT 'nobody' COMMENT '创建人',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by` varchar(31) NOT NULL DEFAULT 'nobody' COMMENT '创建人',
  `remark` varchar(255) DEFAULT NULL COMMENT '备注',
  `version` int NOT NULL DEFAULT '0' COMMENT '版本号',
  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '软删除标记',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_code_version` (`process_code`, `process_version`, `deleted`),
  KEY `idx_code_status` (`process_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程版本表';

-- ---------------------------------------------------------------------
-- 3. 存量表改造：节点配置表（按 process_code + process_version 挂载，随版本快照）
--    注意：原唯一索引名以实际存量库为准，执行前先 SHOW INDEX FROM flowable_node_config 确认
-- ---------------------------------------------------------------------
ALTER TABLE `flowable_node_config`
    CHANGE COLUMN `design_code` `process_code` varchar(64) NOT NULL COMMENT '流程编码',
    ADD COLUMN `process_version` int NOT NULL DEFAULT 1 COMMENT '版本号（与 flowable_process_version 对应）' AFTER `process_code`,
    DROP INDEX `uk_design_code_node`,
    ADD UNIQUE KEY `uk_code_version_node` (`process_code`, `process_version`, `node_key`, `deleted`),
    ADD KEY `idx_code` (`process_code`);

-- ---------------------------------------------------------------------
-- 3.1 存量表补充：节点配置表网关条件列（1.5 排他网关条件分支功能引入）
--     已执行上方 3 号改造的存量库需单独执行本语句
-- ---------------------------------------------------------------------
ALTER TABLE `flowable_node_config`
    ADD COLUMN `condition_expr` varchar(1024) DEFAULT NULL COMMENT '网关出边条件 JSON（GATEWAY 行承载，随 XML 解析更新）' AFTER `node_type`;

-- ---------------------------------------------------------------------
--- 3.2 存量表补充：节点配置表审批策略列（1.7/1.8/1.9 会签/或签/依次审批功能引入）
---     已执行上方 3.1 号改造的存量库需单独执行本语句
-- ---------------------------------------------------------------------
ALTER TABLE `flowable_node_config`
    ADD COLUMN `approve_strategy` varchar(24) DEFAULT NULL COMMENT '审批策略：SINGLE/COUNTERSIGN_ALL/COUNTERSIGN_RATIO/OR_SIGN/SEQUENTIAL，空=SINGLE' AFTER `assignee_value`,
    ADD COLUMN `approve_ratio` decimal(4,2) DEFAULT NULL COMMENT '会签通过比例（0~1，仅 COUNTERSIGN_RATIO 有效）' AFTER `approve_strategy`;

-- =====================================================================
-- 存量数据迁移（flowable_process_design -> flowable_process + flowable_process_version）
-- 注意：存量模型仅保留最新编辑内容，历史部署对应 XML 不可还原，迁移以当前内容为准；
--       迁移前请先备份 flowable_process_design 与 flowable_node_config
-- =====================================================================

-- 4.1 主表迁移：每行设计 -> 主表 1 行
-- INSERT INTO `flowable_process` (`process_code`, `process_name`, `category`, `tenant_code`, `sort`, `create_by`, `update_by`, `remark`)
-- SELECT `design_code`, `design_name`, `category`, `tenant_code`, `sort`, `create_by`, `update_by`, `remark`
-- FROM `flowable_process_design` WHERE `deleted` = 0;

-- 4.2 版本表迁移：每行设计 -> 版本表 1 行
--     DRAFT（未部署过，design_version=1）-> process_version=1 / DRAFT
--     DEPLOYED/DISABLED -> process_version=design_version / DISABLED
-- INSERT INTO `flowable_process_version`
--     (`process_code`, `process_version`, `status`, `xml_content`, `form_key`, `deploy_id`, `proc_def_id`, `tenant_code`, `sort`, `create_by`, `update_by`, `remark`)
-- SELECT `design_code`,
--        CASE WHEN `status` = 'DRAFT' THEN 1 ELSE `design_version` END,
--        CASE WHEN `status` = 'DRAFT' THEN 'DRAFT' ELSE 'DISABLED' END,
--        `xml_content`, `form_key`, `deploy_id`, `proc_def_id`, `tenant_code`, `sort`, `create_by`, `update_by`, `remark`
-- FROM `flowable_process_design` WHERE `deleted` = 0;

-- 4.3 节点配置回填版本号：按其设计行迁移后的版本号（ALTER 中默认 1，此处修正 DEPLOYED/DISABLED 行）
-- UPDATE `flowable_node_config` n
-- JOIN `flowable_process_design` d ON d.design_code = n.design_code AND d.deleted = 0
-- SET n.process_version = CASE WHEN d.status = 'DRAFT' THEN 1 ELSE d.design_version END
-- WHERE n.deleted = 0;

-- 4.4 确认迁移无误后删除存量表
-- DROP TABLE `flowable_process_design`;
