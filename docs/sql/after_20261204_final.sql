-- ============================================================
-- 2026-12 开发完成后的增量迁移脚本
-- 目标：把已有 javascene_* 分库补到 init_sharded_databases.sql 的最终态
-- 说明：
--   1) 可重复执行；不存在的新表会创建，已存在的列/索引只补缺；
--   2) exam_question 按题库无业务数据方案先 TRUNCATE，再删旧列/加 payload；
--   3) qa_record 会先按 (session_id, round_no) 去重，再建唯一键；
--   4) 本脚本不迁移旧 javascene 单体库数据，只处理分库最终表。
-- ============================================================

-- ============================================================
-- 学情数据中台（data-service 独占）：javascene_data
-- 对应文档：26.12.1.2公共契约与学情数据中台——丁宇轩 §4
-- 幂等：CREATE DATABASE/TABLE IF NOT EXISTS，可重复执行
-- ============================================================

CREATE DATABASE IF NOT EXISTS `javascene_data`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `javascene_data`;

-- ------------------------------------------------------------
-- 一、明细层（事实表，唯一键幂等）
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `analysis_answer_fact` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `source`        VARCHAR(8)   NOT NULL COMMENT 'STUDY=刷题 / EXAM=作业',
  `source_id`     BIGINT       NOT NULL COMMENT '来源记录ID',
  `student_id`    BIGINT       NOT NULL,
  `class_id`      BIGINT       NULL COMMENT '冗余：入包时快照班级',
  `question_id`   BIGINT       NOT NULL,
  `chapter_id`    BIGINT       NULL,
  `point_ids`     JSON         NOT NULL COMMENT '知识点ID数组',
  `homework_id`   BIGINT       NULL,
  `is_correct`    TINYINT(1)   NOT NULL COMMENT '满分记1，部分得分记0',
  `score_sum`     INT          NOT NULL DEFAULT 0,
  `full_score`    INT          NOT NULL DEFAULT 0,
  `attempt_count` INT          NOT NULL DEFAULT 1,
  `duration`      INT          NOT NULL DEFAULT 0 COMMENT '作答耗时（秒）',
  `answer_time`   DATETIME     NOT NULL,
  `sync_batch`    VARCHAR(32)  NOT NULL,
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source_question` (`source`, `source_id`, `question_id`),
  KEY `idx_student_time` (`student_id`, `answer_time`),
  KEY `idx_class_time` (`class_id`, `answer_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='答题事实（明细层）';

CREATE TABLE IF NOT EXISTS `analysis_code_fact` (
  `id`           BIGINT      NOT NULL AUTO_INCREMENT,
  `source_id`    BIGINT      NOT NULL COMMENT 'study_code_run_record.id',
  `student_id`   BIGINT      NOT NULL,
  `class_id`     BIGINT      NULL,
  `question_id`  BIGINT      NULL COMMENT 'NULL=自由练习',
  `chapter_id`   BIGINT      NULL,
  `point_ids`    JSON        NULL,
  `judge_status` VARCHAR(8)  NULL COMMENT 'AC/WA/CE/RE...',
  `judge_result` TINYINT     NULL COMMENT '1全过/0部分/-1未判',
  `passed_count` INT         DEFAULT 0,
  `total_count`  INT         DEFAULT 0,
  `run_duration` INT         DEFAULT 0 COMMENT '运行耗时（秒）',
  `submitted_at` DATETIME    NOT NULL,
  `sync_batch`   VARCHAR(32) NOT NULL,
  `create_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`      INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source` (`source_id`),
  KEY `idx_student_time` (`student_id`, `submitted_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='编程判题事实（明细层）';

CREATE TABLE IF NOT EXISTS `analysis_behavior_fact` (
  `id`            BIGINT      NOT NULL AUTO_INCREMENT,
  `source_id`     BIGINT      NOT NULL COMMENT 'study_behavior.id',
  `student_id`    BIGINT      NOT NULL,
  `behavior_type` VARCHAR(32) NOT NULL,
  `chapter_id`    BIGINT      NULL,
  `question_id`   BIGINT      NULL,
  `duration`      INT         DEFAULT 0 COMMENT '秒',
  `event_time`    DATETIME    NOT NULL,
  `sync_batch`    VARCHAR(32) NOT NULL,
  `create_time`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_source` (`source_id`),
  KEY `idx_student_time` (`student_id`, `event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='行为事实（明细层）';

-- ------------------------------------------------------------
-- 二、汇总层（指标，报告与页面只读这里）
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `analysis_student_point_stat` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `student_id`     BIGINT       NOT NULL,
  `chapter_id`     BIGINT       NOT NULL,
  `point_id`       BIGINT       NOT NULL,
  `total_count`    INT          NOT NULL DEFAULT 0 COMMENT '作答次数',
  `correct_count`  INT          NOT NULL DEFAULT 0 COMMENT '满分次数',
  `score_sum`      INT          NOT NULL DEFAULT 0,
  `full_score_sum` INT          NOT NULL DEFAULT 0,
  `mastery`        DECIMAL(5,4) NOT NULL DEFAULT 0 COMMENT '掌握率=score_sum/full_score_sum',
  `accuracy`       DECIMAL(5,4) NOT NULL DEFAULT 0 COMMENT '正确率=correct_count/total_count',
  `last_answer_at` DATETIME     NULL,
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_point` (`student_id`, `point_id`),
  KEY `idx_chapter` (`chapter_id`),
  KEY `idx_mastery` (`mastery`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生知识点掌握汇总';

CREATE TABLE IF NOT EXISTS `analysis_student_chapter_stat` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `student_id`     BIGINT       NOT NULL,
  `chapter_id`     BIGINT       NOT NULL,
  `total_count`    INT          NOT NULL DEFAULT 0,
  `correct_count`  INT          NOT NULL DEFAULT 0,
  `score_sum`      INT          NOT NULL DEFAULT 0,
  `full_score_sum` INT          NOT NULL DEFAULT 0,
  `mastery`        DECIMAL(5,4) NOT NULL DEFAULT 0,
  `accuracy`       DECIMAL(5,4) NOT NULL DEFAULT 0,
  `study_duration` INT          NOT NULL DEFAULT 0 COMMENT '行为+判题耗时累计（秒）',
  `active_days`    INT          NOT NULL DEFAULT 0 COMMENT '近30天活跃天数',
  `last_active_at` DATETIME     NULL,
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_chapter` (`student_id`, `chapter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生章节汇总';

CREATE TABLE IF NOT EXISTS `analysis_class_point_stat` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `class_id`       BIGINT       NOT NULL,
  `chapter_id`     BIGINT       NOT NULL,
  `point_id`       BIGINT       NOT NULL,
  `student_count`  INT          NOT NULL DEFAULT 0 COMMENT '班级在册学生数',
  `answered_count` INT          NOT NULL DEFAULT 0 COMMENT '有作答学生数',
  `avg_mastery`    DECIMAL(5,4) NOT NULL DEFAULT 0,
  `weak_count`     INT          NOT NULL DEFAULT 0 COMMENT '掌握率<阈值的学生数',
  `create_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`        INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_class_point` (`class_id`, `point_id`),
  KEY `idx_chapter` (`chapter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='班级知识点汇总';

-- ------------------------------------------------------------
-- 三、维度与编排
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `analysis_point_dict` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `point_id`    BIGINT        NOT NULL,
  `chapter_id`  BIGINT        NOT NULL,
  `name`        VARCHAR(100)  NOT NULL,
  `difficulty`  TINYINT       DEFAULT 1,
  `weight`      DECIMAL(5,2)  DEFAULT 1.00 COMMENT '来自 knowledge_weight_config',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`     INT           NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_point` (`point_id`),
  KEY `idx_chapter` (`chapter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识点维度镜像';

CREATE TABLE IF NOT EXISTS `analysis_sync_cursor` (
  `id`          BIGINT      NOT NULL AUTO_INCREMENT,
  `entity`      VARCHAR(32) NOT NULL COMMENT 'STUDY_PRACTICE/STUDY_CODE/STUDY_BEHAVIOR/EXAM_GRADING/POINT_DICT/CLASS_SNAPSHOT',
  `watermark`   DATETIME    NOT NULL COMMENT '已同步到的源表 update_time 水位',
  `last_id`     BIGINT      NOT NULL DEFAULT 0 COMMENT '同水位内的翻页游标',
  `create_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`     INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_entity` (`entity`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='增量同步水位';

CREATE TABLE IF NOT EXISTS `analysis_task` (
  `id`            BIGINT      NOT NULL AUTO_INCREMENT,
  `task_type`     VARCHAR(16) NOT NULL COMMENT 'REPORT / REBUILD / SYNC',
  `scope`         VARCHAR(16) NOT NULL COMMENT 'STUDENT / CLASS',
  `target_id`     BIGINT      NOT NULL,
  `chapter_id`    BIGINT      NULL,
  `window_start`  DATE        NULL,
  `window_end`    DATE        NULL,
  `status`        TINYINT     NOT NULL DEFAULT 0 COMMENT '0待处理/1执行中/2成功/3失败',
  `retry_count`   INT         NOT NULL DEFAULT 0,
  `error_msg`     VARCHAR(1000) NULL,
  `started_at`    DATETIME    NULL,
  `finished_at`   DATETIME    NULL,
  `create_time`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`       INT         NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_status` (`status`),
  KEY `idx_target` (`scope`, `target_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学情任务表';

-- ------------------------------------------------------------
-- 四、报告层（data-service 落库；agent-analysis 只返回 JSON）
-- ------------------------------------------------------------

CREATE TABLE IF NOT EXISTS `analysis_report` (
  `id`                   BIGINT       NOT NULL AUTO_INCREMENT,
  `task_id`              BIGINT       NULL,
  `scope`                VARCHAR(16)  NOT NULL COMMENT 'STUDENT / CLASS',
  `target_id`            BIGINT       NOT NULL COMMENT 'student_id / class_id',
  `class_id`             BIGINT       NULL,
  `chapter_id`           BIGINT       NULL,
  `window_start`         DATE         NULL,
  `window_end`           DATE         NULL,
  `master_rate`          DECIMAL(5,4) NULL,
  `correct_rate`         DECIMAL(5,4) NULL,
  `answer_count`         INT          NULL,
  `weak_points`          JSON         NULL COMMENT '薄弱点快照',
  `trend`                JSON         NULL COMMENT '趋势快照',
  `learning_report`      LONGTEXT     NULL COMMENT '学情报告 Markdown',
  `intervention_suggest` LONGTEXT     NULL COMMENT '教学干预建议 Markdown',
  `source`               VARCHAR(8)   NOT NULL COMMENT 'LOCAL / AGENT',
  `status`               TINYINT      NOT NULL DEFAULT 1 COMMENT '1成功/2失败',
  `error_msg`            VARCHAR(1000) NULL,
  `model`                VARCHAR(64)  NULL COMMENT 'Dify 工作流/模型标识',
  `version`              INT          NOT NULL DEFAULT 1 COMMENT '同 scope+target+chapter 递增',
  `generated_at`         DATETIME     NOT NULL,
  `create_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`              INT          NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_target` (`scope`, `target_id`, `chapter_id`),
  KEY `idx_class` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学情报告（data-service 落库）';

CREATE TABLE IF NOT EXISTS `analysis_report_point` (
  `id`          BIGINT        NOT NULL AUTO_INCREMENT,
  `report_id`   BIGINT        NOT NULL,
  `point_id`    BIGINT        NOT NULL,
  `point_name`  VARCHAR(100)  NOT NULL,
  `mastery`     DECIMAL(5,4)  NOT NULL,
  `rank`        INT           NOT NULL COMMENT '薄弱排行（1=最薄弱）',
  `diagnosis`   VARCHAR(1000) NULL COMMENT 'LLM 诊断',
  `actions`     JSON          NULL COMMENT 'LLM 建议动作数组',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted`     INT           NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_report` (`report_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='报告内薄弱点明细';

-- ============================================================
-- 2026-12 增量迁移：把已有库补到 init 最终态
-- 适用：已存在 javascene_* 分库的环境；本脚本可重复执行
-- 注意：exam_question 按“题库无业务数据”方案先 TRUNCATE，再删旧列/加 payload
-- ============================================================

CREATE DATABASE IF NOT EXISTS `javascene_monitor`
    DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_monitor`;

CREATE TABLE IF NOT EXISTS `monitor_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `service_name` varchar(64) NOT NULL,
  `operate_content` varchar(2000) DEFAULT NULL,
  `request_id` varchar(32) DEFAULT NULL,
  `error_info` varchar(2000) DEFAULT NULL,
  `level` varchar(16) NOT NULL DEFAULT 'INFO',
  `cost_ms` bigint DEFAULT NULL,
  `agent_call` tinyint(1) NOT NULL DEFAULT '0',
  `create_user` bigint DEFAULT NULL,
  `update_user` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_service_time` (`service_name`,`create_time`),
  KEY `idx_level_time` (`level`,`create_time`),
  KEY `idx_request` (`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作/异常/智能体调用日志';

USE `javascene_knowledge`;

CREATE TABLE IF NOT EXISTS `knowledge_verify_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_id` varchar(64) DEFAULT NULL,
  `caller` varchar(32) DEFAULT NULL,
  `chapter_id` bigint DEFAULT NULL,
  `biz_id` varchar(64) DEFAULT NULL,
  `verify_mode` varchar(8) DEFAULT NULL,
  `verify_status` varchar(32) DEFAULT NULL,
  `reason_code` varchar(32) DEFAULT NULL,
  `hit_rate` decimal(5,2) DEFAULT NULL,
  `point_coverage` decimal(5,2) DEFAULT NULL,
  `score` decimal(5,2) DEFAULT NULL,
  `threshold` decimal(5,2) DEFAULT NULL,
  `matched_point_ids` json DEFAULT NULL,
  `out_of_scope_point_ids` json DEFAULT NULL,
  `data_version` varchar(32) DEFAULT NULL,
  `cost_ms` int DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_chapter_time` (`chapter_id`,`create_time`),
  KEY `idx_status` (`verify_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教材校验审计日志';

-- ------------------------------------------------------------
-- 幂等辅助过程
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS `add_col_if_missing`;
DELIMITER $$
CREATE PROCEDURE `add_col_if_missing`(
    IN p_schema VARCHAR(64), IN p_table VARCHAR(64),
    IN p_col VARCHAR(64), IN p_def VARCHAR(500)
)
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=p_schema AND table_name=p_table)
       AND NOT EXISTS (SELECT 1 FROM information_schema.columns
                       WHERE table_schema=p_schema AND table_name=p_table AND column_name=p_col) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_schema, '`.`', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
        PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `drop_col_if_exists`;
DELIMITER $$
CREATE PROCEDURE `drop_col_if_exists`(IN p_schema VARCHAR(64), IN p_table VARCHAR(64), IN p_col VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema=p_schema AND table_name=p_table AND column_name=p_col) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_schema, '`.`', p_table, '` DROP COLUMN `', p_col, '`');
        PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `add_index_if_missing`;
DELIMITER $$
CREATE PROCEDURE `add_index_if_missing`(
    IN p_schema VARCHAR(64), IN p_table VARCHAR(64),
    IN p_index VARCHAR(64), IN p_def VARCHAR(500)
)
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=p_schema AND table_name=p_table)
       AND NOT EXISTS (SELECT 1 FROM information_schema.statistics
                       WHERE table_schema=p_schema AND table_name=p_table AND index_name=p_index) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_schema, '`.`', p_table, '` ADD ', p_def);
        PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `drop_index_if_exists`;
DELIMITER $$
CREATE PROCEDURE `drop_index_if_exists`(IN p_schema VARCHAR(64), IN p_table VARCHAR(64), IN p_index VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.statistics
               WHERE table_schema=p_schema AND table_name=p_table AND index_name=p_index) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_schema, '`.`', p_table, '` DROP INDEX `', p_index, '`');
        PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `truncate_if_exists`;
DELIMITER $$
CREATE PROCEDURE `truncate_if_exists`(IN p_schema VARCHAR(64), IN p_table VARCHAR(64))
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=p_schema AND table_name=p_table) THEN
        SET @ddl = CONCAT('TRUNCATE TABLE `', p_schema, '`.`', p_table, '`');
        PREPARE stmt FROM @ddl; EXECUTE stmt; DEALLOCATE PREPARE stmt;
    END IF;
END$$
DELIMITER ;

DROP PROCEDURE IF EXISTS `add_audit_columns`;
DELIMITER $$
CREATE PROCEDURE `add_audit_columns`(IN p_schema VARCHAR(64), IN p_table VARCHAR(64))
BEGIN
    CALL `add_col_if_missing`(p_schema, p_table, 'create_user', 'bigint DEFAULT NULL COMMENT ''创建人ID''');
    CALL `add_col_if_missing`(p_schema, p_table, 'update_user', 'bigint DEFAULT NULL COMMENT ''更新人ID''');
END$$
DELIMITER ;

-- ------------------------------------------------------------
-- 1. 审计列
-- ------------------------------------------------------------
CALL `add_audit_columns`('javascene_system','sys_user');
CALL `add_audit_columns`('javascene_system','sys_student_info');
CALL `add_audit_columns`('javascene_system','sys_teacher_info');
CALL `add_audit_columns`('javascene_system','sys_admin_info');
CALL `add_audit_columns`('javascene_system','sys_class');

CALL `add_audit_columns`('javascene_study','study_practice_record');
CALL `add_audit_columns`('javascene_study','study_code_run_record');
CALL `add_audit_columns`('javascene_study','study_behavior');
CALL `add_audit_columns`('javascene_study','study_learning_progress');

CALL `add_audit_columns`('javascene_exam','exam_question');
CALL `add_audit_columns`('javascene_exam','exam_question_snapshot');
CALL `add_audit_columns`('javascene_exam','exam_question_difficulty_config');
CALL `add_audit_columns`('javascene_exam','exam_grading_task');
CALL `add_audit_columns`('javascene_exam','exam_homework_submit');
CALL `add_audit_columns`('javascene_exam','exam_wrong_question');

CALL `add_audit_columns`('javascene_teach','teach_prepare_record');
CALL `add_audit_columns`('javascene_teach','teach_homework');
CALL `add_audit_columns`('javascene_teach','teach_homework_question');
CALL `add_audit_columns`('javascene_teach','teach_ppt');
CALL `add_audit_columns`('javascene_teach','teach_ppt_template');
CALL `add_audit_columns`('javascene_teach','teach_ppt_theme');

CALL `add_audit_columns`('javascene_knowledge','knowledge_chapter');
CALL `add_audit_columns`('javascene_knowledge','knowledge_point');
CALL `add_audit_columns`('javascene_knowledge','knowledge_content');
CALL `add_audit_columns`('javascene_knowledge','knowledge_concept');
CALL `add_audit_columns`('javascene_knowledge','knowledge_code_snippet');
CALL `add_audit_columns`('javascene_knowledge','knowledge_exercise');
CALL `add_audit_columns`('javascene_knowledge','knowledge_difficult_point');
CALL `add_audit_columns`('javascene_knowledge','knowledge_keyword');
CALL `add_audit_columns`('javascene_knowledge','knowledge_upload_record');
CALL `add_audit_columns`('javascene_knowledge','knowledge_weight_config');

CALL `add_audit_columns`('javascene_data','analysis_answer_fact');
CALL `add_audit_columns`('javascene_data','analysis_code_fact');
CALL `add_audit_columns`('javascene_data','analysis_behavior_fact');
CALL `add_audit_columns`('javascene_data','analysis_student_point_stat');
CALL `add_audit_columns`('javascene_data','analysis_student_chapter_stat');
CALL `add_audit_columns`('javascene_data','analysis_class_point_stat');
CALL `add_audit_columns`('javascene_data','analysis_point_dict');
CALL `add_audit_columns`('javascene_data','analysis_sync_cursor');
CALL `add_audit_columns`('javascene_data','analysis_task');
CALL `add_audit_columns`('javascene_data','analysis_report');
CALL `add_audit_columns`('javascene_data','analysis_report_point');

-- ------------------------------------------------------------
-- 2. exam：题库 payload 一步到位
-- ------------------------------------------------------------
CALL `truncate_if_exists`('javascene_exam','exam_question');
CALL `drop_col_if_exists`('javascene_exam','exam_question','options');
CALL `drop_col_if_exists`('javascene_exam','exam_question','requirements');
CALL `drop_col_if_exists`('javascene_exam','exam_question','code_framework');
CALL `drop_col_if_exists`('javascene_exam','exam_question','render_config');
CALL `drop_col_if_exists`('javascene_exam','exam_question','test_cases');
CALL `add_col_if_missing`('javascene_exam','exam_question','payload',
  'json NOT NULL COMMENT ''题型独有持久化状态，带 v 版本号'' AFTER `knowledge_points`');

CALL `add_col_if_missing`('javascene_exam','exam_question_snapshot','schema_version',
  'int NOT NULL DEFAULT 1 COMMENT ''快照信封版本'' AFTER `fingerprint`');

CALL `add_col_if_missing`('javascene_exam','exam_grading_task','retry_count',
  'int NOT NULL DEFAULT 0 COMMENT ''已重试次数''');
CALL `add_col_if_missing`('javascene_exam','exam_grading_task','override_score',
  'int DEFAULT NULL COMMENT ''覆写后总分''');
CALL `add_col_if_missing`('javascene_exam','exam_grading_task','override_by',
  'bigint DEFAULT NULL COMMENT ''覆写教师ID''');
CALL `add_col_if_missing`('javascene_exam','exam_grading_task','override_time',
  'datetime DEFAULT NULL COMMENT ''覆写时间''');
CALL `add_index_if_missing`('javascene_exam','exam_grading_task','idx_update_id',
  'KEY `idx_update_id` (`update_time`,`id`)');

-- ------------------------------------------------------------
-- 3. teach：快照与备课版本
-- ------------------------------------------------------------
CALL `add_col_if_missing`('javascene_teach','teach_homework_question','schema_version',
  'int NOT NULL DEFAULT 1 COMMENT ''快照信封版本'' AFTER `question_id`');
CALL `add_col_if_missing`('javascene_teach','teach_homework_question','payload',
  'json DEFAULT NULL COMMENT ''题型独有快照'' AFTER `type`');
CALL `add_col_if_missing`('javascene_teach','teach_prepare_record','version',
  'int NOT NULL DEFAULT 1 COMMENT ''同教师同章节备课版本号'' AFTER `teacher_id`');

-- ------------------------------------------------------------
-- 4. qa_record：唯一轮次
-- ------------------------------------------------------------
USE `javascene_knowledge`;
DELETE q1 FROM `qa_record` q1 JOIN `qa_record` q2
  ON q1.session_id=q2.session_id AND q1.round_no=q2.round_no AND q1.id<q2.id;
CALL `drop_index_if_exists`('javascene_knowledge','qa_record','idx_session_round');
CALL `add_index_if_missing`('javascene_knowledge','qa_record','uk_session_round',
  'UNIQUE KEY `uk_session_round` (`session_id`,`round_no`)');

-- ------------------------------------------------------------
-- 5. 清理过程
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS `add_audit_columns`;
DROP PROCEDURE IF EXISTS `add_col_if_missing`;
DROP PROCEDURE IF EXISTS `drop_col_if_exists`;
DROP PROCEDURE IF EXISTS `add_index_if_missing`;
DROP PROCEDURE IF EXISTS `drop_index_if_exists`;
DROP PROCEDURE IF EXISTS `truncate_if_exists`;
