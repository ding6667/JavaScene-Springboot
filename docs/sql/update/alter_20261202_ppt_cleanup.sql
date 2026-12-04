-- ============================================================
-- 备课 PPT 渲染改造 · 清理旧兼容链路（无历史数据兼容口径）
-- 依据：docs/work/26.11.1.1后端PPT 生成与渲染改造 —— 丁宇轩.md
-- 说明：项目开发阶段、无真实用户，直接删除只为历史版本 PPT 存在的字段；
--       本脚本假设已执行过 alter_20261030_ppt_render.sql（本地已执行）。
-- 目标库: javascene_teach
-- ============================================================
USE `javascene_teach`;

-- 0. 开发期测试数据清理（旧记录只有 pptx_md，删除后无 IR 可渲染）
DELETE FROM `teach_ppt`;
DELETE FROM `teach_prepare_record`;

-- 1. teach_ppt：只保留文件记录本身；新增 record_id 建立与备课记录的直接关联
ALTER TABLE `teach_ppt`
    DROP COLUMN `md_content`,
    DROP COLUMN `file_size`,
    DROP COLUMN `chapter_id`,
    DROP COLUMN `slide_count`,
    DROP COLUMN `render_version`,
    ADD COLUMN `record_id` bigint NOT NULL COMMENT '关联备课记录ID' AFTER `id`,
    ADD KEY `idx_record_id` (`record_id`);

-- 2. teach_prepare_record：IR 是唯一内容源，删除 Markdown 与灰度字段
ALTER TABLE `teach_prepare_record`
    DROP COLUMN `pptx_md`,
    DROP COLUMN `deck_source`,
    DROP COLUMN `render_version`;

-- 3. teach_ppt_theme：token_json 为唯一令牌源，删除 CSS 全文
--    （4 套存量主题先行回填令牌，与 css_text 实测值一致）
UPDATE `teach_ppt_theme` SET `token_json` = '{"colors":{"bg":"#FFFFFF","surface":"#F0F4F8","accent":"#1A56A0","accentSoft":"#E8F0FA","heading":"#1A56A0","text":"#333333","textMuted":"#666666","border":"#D0D7DE","codeBg":"#2D2D2D","codeText":"#F8F8F2","tableHeaderBg":"#1A56A0","tableHeaderText":"#FFFFFF","danger":"#C7254E","success":"#1E8E5A"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java标准教学","version":1}}' WHERE `theme_code` = 'java-default';
UPDATE `teach_ppt_theme` SET `token_json` = '{"colors":{"bg":"#1E1E1E","surface":"#252526","accent":"#4FC3F7","accentSoft":"#243238","heading":"#4FC3F7","text":"#E8E8E8","textMuted":"#9E9E9E","border":"#3A3A3A","codeBg":"#252526","codeText":"#D4D4D4","tableHeaderBg":"#4FC3F7","tableHeaderText":"#1E1E1E","danger":"#FFCA28","success":"#81D4FA"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java暗色演示","version":1}}' WHERE `theme_code` = 'java-dark';
UPDATE `teach_ppt_theme` SET `token_json` = '{"colors":{"bg":"#FAFAFA","surface":"#F0F0F0","accent":"#2C2C2C","accentSoft":"#E5E5E5","heading":"#2C2C2C","text":"#2C2C2C","textMuted":"#888888","border":"#DDDDDD","codeBg":"#FFFFFF","codeText":"#333333","tableHeaderBg":"#2C2C2C","tableHeaderText":"#FFFFFF","danger":"#D63384","success":"#2C2C2C"},"fonts":{"heading":"Noto Serif SC","body":"Noto Serif SC","mono":"Consolas"},"meta":{"name":"Java极简","version":1}}' WHERE `theme_code` = 'java-minimal';
UPDATE `teach_ppt_theme` SET `token_json` = '{"colors":{"bg":"#667EEA","surface":"#5A4B8C","accent":"#FFD54F","accentSoft":"#828ECE","heading":"#FFD54F","text":"#FFFFFF","textMuted":"#E0E0E0","border":"#FFFFFF66","codeBg":"#00000059","codeText":"#F8F8F2","tableHeaderBg":"#FFD54F","tableHeaderText":"#5E35B1","danger":"#FFD54F","success":"#FFF3E0"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"gradient":{"from":"#667EEA","to":"#764BA2","angle":135},"meta":{"name":"Java活泼渐变","version":1}}' WHERE `theme_code` = 'java-uncover';
ALTER TABLE `teach_ppt_theme`
    DROP COLUMN `css_text`;

-- 4. teach_ppt_template：design_tokens / preview_image 为死列（零调用、种子全 NULL）
ALTER TABLE `teach_ppt_template`
    DROP COLUMN `design_tokens`,
    DROP COLUMN `preview_image`;
