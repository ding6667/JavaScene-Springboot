-- ============================================================
-- qa 分层整改：qa_record 由 javascene_agent_qa 迁入 javascene_knowledge
-- 对应文档：26.12.2.2知识校验与答疑智能体——唐罗晨阳 §5
-- 开发阶段幂等脚本：保留旧表，确认后再手工下线
-- ============================================================

CREATE DATABASE IF NOT EXISTS `javascene_knowledge`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

-- 结构完全复制旧表（含索引、注释、字符集）
CREATE TABLE IF NOT EXISTS `javascene_knowledge`.`qa_record`
    LIKE `javascene_agent_qa`.`qa_record`;

-- 按主键幂等复制；重复执行不会产生重复行
INSERT IGNORE INTO `javascene_knowledge`.`qa_record`
SELECT * FROM `javascene_agent_qa`.`qa_record`;

-- 核对用
SELECT 'agent_qa' AS source, COUNT(*) AS cnt FROM `javascene_agent_qa`.`qa_record`
UNION ALL
SELECT 'knowledge' AS source, COUNT(*) AS cnt FROM `javascene_knowledge`.`qa_record`;
