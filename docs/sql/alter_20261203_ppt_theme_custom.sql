-- ============================================================
-- PPT 主题自定义与可视化编辑：teach_ppt_theme 扩展
-- 依据: docs/work/26.12/26.12.1.1PPT主题自定义与可视化编辑——功能开发文档.md 4.1
-- 可回滚；新增列全部可空或带默认值，旧代码读写不受影响
-- ============================================================
USE `javascene_teach`;

ALTER TABLE `teach_ppt_theme`
    ADD COLUMN `is_custom` tinyint NOT NULL DEFAULT 0
        COMMENT '是否教师自定义：1=是，0=系统预置' AFTER `sort_order`,
    ADD COLUMN `teacher_id` bigint DEFAULT NULL
        COMMENT '自定义主题归属教师ID（系统预置为 NULL）' AFTER `is_custom`,
    ADD COLUMN `bg_image` varchar(255) DEFAULT NULL
        COMMENT '背景图资产文件名（与 token_json.bgImage.assetId 一致，冗余列，供清理任务扫描）' AFTER `token_json`,
    ADD COLUMN `base_theme_code` varchar(64) DEFAULT NULL
        COMMENT '派生来源主题编码（另存为时记录，便于追溯）' AFTER `bg_image`,
    ADD COLUMN `sample_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL
        COMMENT '示例稿件 SlideDeck JSON（1~3 页，仅用于主题示例与实时预览）' AFTER `base_theme_code`,
    ADD KEY `idx_theme_owner` (`teacher_id`, `is_custom`),
    ADD KEY `idx_theme_active` (`is_active`, `deleted`);

-- 回滚:
-- ALTER TABLE `teach_ppt_theme`
--     DROP INDEX `idx_theme_owner`, DROP INDEX `idx_theme_active`,
--     DROP COLUMN `sample_json`, DROP COLUMN `base_theme_code`, DROP COLUMN `bg_image`,
--     DROP COLUMN `teacher_id`, DROP COLUMN `is_custom`;
