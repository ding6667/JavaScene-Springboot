-- ============================================================
-- 题库题型扩展：一步到位 DDL
-- 对应详细设计：docs/work/26.12/26.11.1.1题库题型扩展实现方案.md §5.1/§11
-- 前提：题库无业务数据；执行前请确认 exam_question 可清空。
-- 警告：本脚本会清空题库表并删除 5 个旧列，执行前先备份。
-- ============================================================

USE `javascene_exam`;

-- 0) 如存在测试期快照/错题/作业题引用，按需先清理（默认注释，确认后再开）
-- DELETE FROM `javascene_exam`.`exam_question_snapshot`;
-- DELETE FROM `javascene_exam`.`exam_wrong_question`;
-- DELETE FROM `javascene_teach`.`teach_homework_question`;

-- 1) 清空题库：保证 DROP COLUMN / ADD NOT NULL 不受存量行影响
TRUNCATE TABLE `javascene_exam`.`exam_question`;

-- 2) 旧独有列整体下线，新增统一 payload
ALTER TABLE `javascene_exam`.`exam_question`
  DROP COLUMN `options`,
  DROP COLUMN `requirements`,
  DROP COLUMN `code_framework`,
  DROP COLUMN `render_config`,
  DROP COLUMN `test_cases`,
  ADD COLUMN `payload` JSON NOT NULL
    COMMENT '题型独有持久化状态（options/requirements/codeFramework/testCases），带 v 版本号'
    AFTER `knowledge_points`;

-- 3) 快照表适配统一信封
ALTER TABLE `javascene_exam`.`exam_question_snapshot`
  ADD COLUMN `schema_version` INT NOT NULL DEFAULT 1
    COMMENT '快照信封版本' AFTER `fingerprint`;

ALTER TABLE `javascene_teach`.`teach_homework_question`
  ADD COLUMN `schema_version` INT NOT NULL DEFAULT 1
    COMMENT '快照信封版本' AFTER `question_id`,
  ADD COLUMN `payload` JSON NULL
    COMMENT '题型独有快照（新题型用；6 种存量题型仍用平铺列）' AFTER `type`;

-- 4) 核对：exam_question 应只剩公共列 + payload；两张快照表应有 schema_version/payload
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'javascene_exam' AND TABLE_NAME = 'exam_question'
ORDER BY ORDINAL_POSITION;

SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE (TABLE_SCHEMA = 'javascene_exam' AND TABLE_NAME = 'exam_question_snapshot')
   OR (TABLE_SCHEMA = 'javascene_teach' AND TABLE_NAME = 'teach_homework_question')
ORDER BY TABLE_SCHEMA, TABLE_NAME, ORDINAL_POSITION;
