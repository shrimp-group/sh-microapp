-- =============================================================
-- 流程通知记录表（待办提醒/催办）micro-flowable-notify-ddl.sql
-- 需手动执行建表（历史 DDL 脚本执行后按惯例随提交删除）
-- =============================================================

-- 通知记录：notify_type=TODO 待办提醒 / URGE 催办；唯一索引 uk_proc_node_user_type 兜底幂等与频控并发
CREATE TABLE IF NOT EXISTS `flowable_notify_record` (
    `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
    `notify_type` varchar(16) NOT NULL COMMENT '通知类型：TODO/URGE',
    `proc_ins_id` varchar(64) NOT NULL COMMENT '流程实例 ID',
    `node_key` varchar(64) DEFAULT NULL COMMENT '节点 key',
    `user_code` varchar(64) NOT NULL COMMENT '通知目标用户',
    `notify_time` datetime NOT NULL COMMENT '通知时间',
    `tenant_code` varchar(31) DEFAULT NULL COMMENT '租户编码',
    `sort` int DEFAULT 0 COMMENT '排序',
    `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by` varchar(31) DEFAULT NULL COMMENT '创建人',
    `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_by` varchar(31) DEFAULT NULL COMMENT '修改人',
    `remark` varchar(255) DEFAULT NULL COMMENT '备注',
    `version` int DEFAULT 1 COMMENT '乐观锁',
    `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除 0=未删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_proc_node_user_type` (`proc_ins_id`, `node_key`, `user_code`, `notify_type`),
    KEY `idx_proc_user` (`proc_ins_id`, `user_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='流程通知记录';
