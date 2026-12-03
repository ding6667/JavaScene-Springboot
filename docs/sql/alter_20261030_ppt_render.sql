-- ============================================================
-- 备课 PPT 生成与渲染全链路改造 增量 DDL
-- 依据: docs/work/26.11.1.1后端PPT 生成与渲染改造 —— 丁宇轩.md 第 8.1 节
-- 目标库: javascene_teach
-- 新增列全部可空或带默认值，旧代码读写不受影响，可灰度回滚
-- ============================================================
USE `javascene_teach`;

-- 1. 备课记录：保存 IR 原文、页数与渲染版本
ALTER TABLE teach_prepare_record
    ADD COLUMN slides_json    longtext NULL COMMENT '完整 SlideDeck JSON（含 schemaVersion，权威 IR）' AFTER pptx_md,
    ADD COLUMN deck_source    varchar(16) NULL COMMENT 'IR 来源：MODEL=结构化解析，DEGRADED=Markdown降级解析；与 slides_json.source 一致' AFTER slides_json,
    ADD COLUMN render_version int NOT NULL DEFAULT 0 COMMENT '渲染器版本，0=旧版marp2pptx，>=1=OOXML原生渲染' AFTER deck_source,
    ADD COLUMN slide_count    int NULL COMMENT '幻灯片页数（IR 拆页后结果；文件未产出也有值）' AFTER render_version;

-- 2. PPT 文件记录：页数与生成方式，便于排查与统计
--    md_content 放宽为可空：新链路存在「仅 slides、无 pptx_md」的记录（文档 15.2 灰度结束后 pptx_md 摘除）
ALTER TABLE teach_ppt
    ADD COLUMN slide_count    int NULL COMMENT '幻灯片页数（与 teach_prepare_record.slide_count 一致）',
    ADD COLUMN render_version int NOT NULL DEFAULT 0 COMMENT '渲染器版本',
    MODIFY COLUMN md_content  longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT 'PPT原始Markdown内容（仅 slides 生成的记录为 NULL）';

-- 3. 主题令牌
ALTER TABLE teach_ppt_theme
    ADD COLUMN token_json json NULL COMMENT '主题令牌（颜色/字体/字号阶/间距），为空时按 css_text 自动推导';

-- ============================================================
-- 回滚（按需执行）
-- ALTER TABLE teach_prepare_record DROP COLUMN slide_count, DROP COLUMN render_version, DROP COLUMN deck_source, DROP COLUMN slides_json;
-- ALTER TABLE teach_ppt DROP COLUMN render_version, DROP COLUMN slide_count;
-- ALTER TABLE teach_ppt_theme DROP COLUMN token_json;
-- ============================================================