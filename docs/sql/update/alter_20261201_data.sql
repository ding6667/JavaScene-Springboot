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
