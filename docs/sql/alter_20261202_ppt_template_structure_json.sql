-- ============================================================
-- PPT 模板页面卡片源数据（页面编排编辑器）
-- 日期：2026-12-02
-- 说明：structure_json 存编辑器卡片数组 [{layout,title}]；
--       structure_md 仍为生成口径（由卡片编译而来），备课链路零改动。
-- ============================================================

ALTER TABLE teach_ppt_template
  ADD COLUMN structure_json JSON NULL COMMENT '页面卡片源数据（编辑器读写，structure_md 仍为生成口径）' AFTER structure_md;
