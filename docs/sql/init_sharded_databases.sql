-- ============================================================
-- JavaScene 微服务分库一键初始化脚本
-- 生成日期: 2026-11-08
-- 内容: 7 个服务库 + 50 张表结构 + 系统必须种子数据
-- 不含: 运行时/测试产生的业务数据（用户/班级/教材/练习/问答记录等）
-- 增量: javascene_data 11 张学情中台表见 alter_20261201_data.sql；
--       qa_record 迁移见 migrate_20261203_qa_record.sql（本脚本已把 qa_record 建在 javascene_knowledge）
-- 幂等: CREATE DATABASE/TABLE IF NOT EXISTS + INSERT IGNORE，可重复执行
-- 用法: mysql -h127.0.0.1 -P3306 -uroot -p --default-character-set=utf8mb4 < init_sharded_databases.sql
-- ============================================================

SET NAMES utf8mb4;

-- ------------------------------------------------------------
-- 数据库: javascene_system
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_system` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_system`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_admin_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '关联 sys_user.id',
  `admin_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '管理员工号',
  `permission_level` tinyint DEFAULT '1' COMMENT '权限级别：1=普通管理员，2=超级管理员',
  `department` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '所属部门',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='管理员信息扩展表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_class` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '涓婚敭ID',
  `class_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '鐝?骇鍚嶇О',
  `teacher_id` bigint DEFAULT NULL COMMENT '浠昏?鏁欏笀锛屽叧鑱?sys_user.id',
  `grade` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '骞寸骇锛屽? 2024绾',
  `student_count` int DEFAULT '0' COMMENT '瀛︾敓浜烘暟锛屾湇鍔＄?缁熻?',
  `course_id` bigint DEFAULT NULL COMMENT '鎵?睘璇剧▼ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_teacher_id` (`teacher_id`),
  KEY `idx_course_id` (`course_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='鐝?骇涓绘暟鎹?〃';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `perm_code` varchar(100) NOT NULL COMMENT '权限编码（如：student:delete）',
  `perm_name` varchar(50) DEFAULT NULL COMMENT '权限名称（如：删除学生）',
  `parent_id` bigint DEFAULT '0' COMMENT '父级ID（用于菜单树）',
  `type` tinyint DEFAULT NULL COMMENT '类型：1-菜单，2-按钮/权限点',
  PRIMARY KEY (`id`),
  UNIQUE KEY `perm_code` (`perm_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='权限表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_role` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `role_code` varchar(50) NOT NULL COMMENT '角色编码（如：ROLE_TEACHER）',
  `role_name` varchar(50) NOT NULL COMMENT '角色名称（如：教师）',
  `role_desc` varchar(255) DEFAULT NULL COMMENT '角色描述',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_role_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `role_id` bigint NOT NULL,
  `permission_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_perm` (`role_id`,`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色权限关联表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_student_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '关联 sys_user.id',
  `student_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '学号（唯一）',
  `class_id` bigint DEFAULT NULL COMMENT '班级ID',
  `class_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '班级名称（冗余）',
  `grade` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '年级（如 2024级）',
  `major` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '专业',
  `college` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '学院',
  `enroll_year` int DEFAULT NULL COMMENT '入学年份',
  `graduation_year` int DEFAULT NULL COMMENT '毕业年份（如 2028）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  UNIQUE KEY `uk_student_no` (`student_no`),
  KEY `idx_class_id` (`class_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生信息扩展表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_teacher_info` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '关联 sys_user.id',
  `teacher_no` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '工号（唯一）',
  `title` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '职称（讲师/副教授/教授）',
  `college` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '所属学院',
  `department` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '所属系/教研室',
  `office` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '办公室',
  `research_area` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '研究方向',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_id` (`user_id`),
  UNIQUE KEY `uk_teacher_no` (`teacher_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教师信息扩展表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) NOT NULL COMMENT '登录账号（唯一）',
  `password` varchar(255) NOT NULL COMMENT '密码（BCrypt加密）',
  `real_name` varchar(50) DEFAULT NULL COMMENT '真实姓名（教师姓名）',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱（用于找回密码）',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像URL',
  `enabled` tinyint(1) DEFAULT '1' COMMENT '账号状态：0-禁用，1-启用',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) DEFAULT NULL COMMENT '最后登录IP',
  `deleted` tinyint(1) DEFAULT '0' COMMENT '逻辑删除（0-未删，1-已删）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `role_id` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  KEY `idx_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `sys_user_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID（外键）',
  `role_id` bigint NOT NULL COMMENT '角色ID（外键）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`,`role_id`) COMMENT '防止重复关联',
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `standard_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `standard_name` varchar(200) NOT NULL COMMENT '标准名称',
  `standard_content` json NOT NULL COMMENT '评分标准内容(Markdown)',
  `is_current` tinyint NOT NULL DEFAULT '0' COMMENT '是否当前使用: 0=否, 1=是',
  `user_id` bigint DEFAULT NULL COMMENT '创建人/来源',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_is_current` (`is_current`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评分标准配置表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- 种子数据: sys_role
USE `javascene_system`;
INSERT IGNORE INTO `sys_role` (`id`, `role_code`, `role_name`, `role_desc`, `create_time`, `update_time`) VALUES (1,'1001','STUDENT','普通学生','2026-09-04 16:10:13','2026-09-04 16:10:21'),(2,'1002','TEACHER','普通教师','2026-09-04 16:10:46','2026-09-04 16:10:46'),(3,'1003','ADMIN','系统管理员','2026-09-04 16:11:18','2026-10-25 15:23:55');

-- ------------------------------------------------------------
-- 数据库: javascene_study
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_study` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_study`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `study_behavior` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '学生ID',
  `behavior_type` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '行为类型（BehaviorType.code，如 code_debug）',
  `chapter_id` bigint DEFAULT NULL COMMENT '关联章节ID',
  `question_id` bigint DEFAULT NULL COMMENT '关联题目ID',
  `duration` int DEFAULT '0' COMMENT '行为耗时（秒）',
  `detail` json DEFAULT NULL COMMENT '行为详情（JSON）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除：0=未删，1=已删',
  PRIMARY KEY (`id`),
  KEY `idx_user_type_time` (`user_id`,`behavior_type`,`create_time`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_question_id` (`question_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习行为记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `study_code_run_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `chapter_id` bigint DEFAULT NULL COMMENT '关联章节ID',
  `question_id` bigint DEFAULT NULL COMMENT '关联题目ID（NULL=自由练习）',
  `code_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '用户提交的代码',
  `run_result` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '运行输出结果',
  `error_msg` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '编译/运行时错误信息',
  `error_line` int DEFAULT NULL COMMENT '错误行号',
  `error_line_list` json DEFAULT NULL COMMENT '错误行号列表（AI 返回）',
  `status` tinyint DEFAULT '1' COMMENT '1=成功，2=编译错误，3=运行时错误',
  `judge_status` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'AC/WA/TLE/MLE/RE/CE/OLE/SV/SE',
  `judge_result` tinyint DEFAULT '-1' COMMENT '1=全通过，0=部分通过，-1=未判题',
  `test_result` json DEFAULT NULL COMMENT '测试用例执行结果',
  `passed_count` int DEFAULT '0' COMMENT '通过用例数',
  `total_count` int DEFAULT '0' COMMENT '总用例数',
  `run_duration` int DEFAULT '0' COMMENT '运行耗时（毫秒）',
  `memory_used` int DEFAULT '0' COMMENT '内存占用（KB）',
  `error_reason` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '错误原因（AI 调试返回）',
  `optimize_suggest` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '优化建议（AI 调试返回）',
  `standard_idea` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '标准解题思路（AI 调试返回）',
  `knowledge_points` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关联知识点（逗号分隔）',
  `code_quality` json DEFAULT NULL COMMENT '代码质量评分',
  `complexity` json DEFAULT NULL COMMENT '复杂度分析',
  `steps` json DEFAULT NULL COMMENT '分步引导',
  `common_mistakes` json DEFAULT NULL COMMENT '常见错误对比',
  `improvements` json DEFAULT NULL COMMENT '改进建议',
  `related_knowledge` json DEFAULT NULL COMMENT '关联教材',
  `similar_questions` json DEFAULT NULL COMMENT '相似题推荐',
  `encouragement` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '鼓励性话语',
  `learning_suggestion` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '学习建议',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_question_id` (`question_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='代码运行记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `study_learning_progress` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID',
  `progress_rate` int DEFAULT '0' COMMENT '本章进度（0-100）',
  `study_duration` int DEFAULT '0' COMMENT '累计学习时长（秒）',
  `last_study_time` datetime DEFAULT NULL COMMENT '最后学习时间',
  `is_completed` tinyint DEFAULT '0' COMMENT '是否完成',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_chapter` (`user_id`,`chapter_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学习进度表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `study_practice_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '学生ID',
  `question_id` bigint NOT NULL COMMENT '题目ID',
  `chapter_id` bigint DEFAULT NULL COMMENT '章节ID',
  `practice_mode` tinyint NOT NULL DEFAULT '1' COMMENT '练习模式：1=随机，2=章节专项，3=错题重做',
  `answer_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '学生答案',
  `duration` int DEFAULT '0' COMMENT '耗时（秒）',
  `attempt_count` int DEFAULT '1' COMMENT '尝试次数',
  `is_correct` tinyint DEFAULT NULL COMMENT '是否正确：1=正确，0=错误',
  `score` int DEFAULT NULL COMMENT '得分（主观题部分得分时用）',
  `run_record_id` bigint DEFAULT NULL COMMENT '关联最后一次代码运行记录ID',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0=草稿，1=已提交',
  `submit_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_question` (`user_id`,`question_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_run_record_id` (`run_record_id`),
  KEY `idx_practice_mode` (`practice_mode`),
  KEY `idx_status` (`status`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生自主练习记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `study_question_status` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '学生ID',
  `question_id` bigint NOT NULL COMMENT '题目ID',
  `status` tinyint DEFAULT '0' COMMENT '0=未做，1=尝试过，2=已通过',
  `attempt_count` int DEFAULT '0' COMMENT '尝试次数',
  `first_ac_time` datetime DEFAULT NULL COMMENT '首次通过时间',
  `last_submit_time` datetime DEFAULT NULL COMMENT '最后提交时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_question` (`user_id`,`question_id`),
  KEY `idx_user_status` (`user_id`,`status`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生题目状态表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- ------------------------------------------------------------
-- 数据库: javascene_teach
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_teach` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_teach`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_homework` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '作业标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '作业内容/描述',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `deadline` datetime NOT NULL COMMENT '截止时间',
  `allow_late_submit` tinyint NOT NULL DEFAULT '0' COMMENT '是否允许迟交：0否 1是',
  `teacher_id` bigint NOT NULL COMMENT '发布教师ID',
  `class_id` bigint DEFAULT NULL COMMENT '发布班级ID（NULL表示全年级）',
  `grade` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '年级（class_id为空时表示全年级作业）',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态（1=未发布，2=已发布，3=已截止，4=已归档）',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `close_time` datetime DEFAULT NULL COMMENT '关闭时间',
  `close_reason` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关闭原因',
  `total_score` int NOT NULL DEFAULT '0' COMMENT '作业总分',
  `question_count` int NOT NULL DEFAULT '0' COMMENT '题目数量',
  `submitted_count` int NOT NULL DEFAULT '0' COMMENT '提交数量',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_teacher_id` (`teacher_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_class_id` (`class_id`),
  KEY `idx_status` (`status`),
  KEY `idx_deadline` (`deadline`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_homework_question` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `homework_id` bigint NOT NULL COMMENT '作业ID',
  `question_id` bigint NOT NULL COMMENT '题目ID（关联 exam_question）',
  `schema_version` int NOT NULL DEFAULT '1' COMMENT '快照信封版本',
  `source_type` tinyint DEFAULT NULL COMMENT '来源：1教材习题生成 2AI生成 3人工录入',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '题干快照（发布时固化）',
  `short_title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '简短题目快照（一句话概括）',
  `render_config` json DEFAULT NULL COMMENT '前端渲染配置快照（填空 blankCount、选择 choiceMode 等）',
  `type` tinyint DEFAULT NULL COMMENT '题型：1选择 2填空 3判断 4程序阅读 5编程 6简答',
  `payload` json DEFAULT NULL COMMENT '题型独有快照（新题型用；6 种存量题型仍用平铺列）',
  `options` json DEFAULT NULL COMMENT '选项快照（选择题用）',
  `answer` json DEFAULT NULL COMMENT '标准答案快照（教师可见，学生端不返回）',
  `analysis` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '解析快照',
  `code_framework` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '编程题代码框架快照（发布时固化，学生答题编辑器直接用它初始化）',
  `requirements` json DEFAULT NULL COMMENT '作答要求快照（JSON数组，主观题/编程题）',
  `hints` json DEFAULT NULL COMMENT '阶梯提示快照（JSON数组，学生按需展开）',
  `solution_outline` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '解题思路快照（做错后可展示）',
  `test_cases` json DEFAULT NULL COMMENT '测试用例快照（JSON数组，重做判题凭据，禁止下发学生端）',
  `judge_mode` tinyint DEFAULT NULL COMMENT '判题方式快照：1=AI批改 2=测试用例判题 3=混合',
  `difficulty` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '难度名称快照（如 简单/进阶/拔高）',
  `chapter_id` bigint DEFAULT NULL COMMENT '章节ID快照',
  `knowledge_points` json DEFAULT NULL COMMENT '知识点快照',
  `default_score` int DEFAULT NULL COMMENT '题目默认分值（快照，用于score为空时兜底）',
  `page` int DEFAULT NULL COMMENT '教材页码（教材题快照）',
  `sort_order` int DEFAULT '0' COMMENT '题目排序',
  `score` int DEFAULT NULL COMMENT '本题分值（NULL则使用题目默认分值）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_homework_question` (`homework_id`,`question_id`),
  KEY `idx_homework_id` (`homework_id`),
  KEY `idx_question_id` (`question_id`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业题目关联表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_ppt` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `record_id` bigint NOT NULL COMMENT '关联备课记录ID',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件名（含UUID）',
  `file_path` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '文件存储路径',
  `download_count` int DEFAULT '0' COMMENT '下载次数',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_record_id` (`record_id`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PPT文件记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_ppt_template` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '模板名称',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '模板说明',
  `theme_code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '视觉主题编码',
  `structure_md` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '内容结构（MD 骨架）',
  `structure_json` json DEFAULT NULL COMMENT '页面卡片源数据（编辑器读写，structure_md 仍为生成口径）',
  `is_system` tinyint NOT NULL DEFAULT '0' COMMENT '是否系统预设',
  `teacher_id` bigint DEFAULT NULL COMMENT '教师ID（自定义模板）',
  `is_active` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用',
  `sort_order` int DEFAULT '0' COMMENT '排序',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_teacher_id` (`teacher_id`),
  KEY `idx_is_system` (`is_system`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='PPT模板表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_ppt_theme` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `theme_code` varchar(64) NOT NULL COMMENT '主题编码，被 teach_ppt_template.theme_code 引用',
  `name` varchar(128) NOT NULL COMMENT '主题名称',
  `description` varchar(100) DEFAULT NULL COMMENT '主题外观描述',
  `token_json` json DEFAULT NULL COMMENT '主题令牌（颜色/字体/字号阶/间距），唯一令牌源',
  `bg_image` varchar(255) DEFAULT NULL COMMENT '背景图资产文件名（与 token_json.bgImage.assetId 一致，冗余列）',
  `base_theme_code` varchar(64) DEFAULT NULL COMMENT '派生来源主题编码',
  `sample_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '示例稿件 SlideDeck JSON（1~3 页）',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本号，更新时 +1，前端据此失效缓存',
  `is_active` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0禁用',
  `sort_order` int NOT NULL DEFAULT '0',
  `is_custom` tinyint NOT NULL DEFAULT '0' COMMENT '是否教师自定义：1=是，0=系统预置',
  `teacher_id` bigint DEFAULT NULL COMMENT '自定义主题归属教师ID（系统预置为 NULL）',
  `deleted` tinyint NOT NULL DEFAULT '0',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_theme_code` (`theme_code`),
  KEY `idx_theme_owner` (`teacher_id`, `is_custom`),
  KEY `idx_theme_active` (`is_active`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='PPT主题';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `teach_prepare_record` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID',
  `teacher_id` bigint NOT NULL COMMENT '教师ID',
  `version` int NOT NULL DEFAULT '1' COMMENT '同教师同章节备课版本号',
  `lesson_plan` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '教案内容（Markdown）',
  `key_points` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '重难点清单（Markdown）',
  `homework` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '课后习题（Markdown）',
  `lab` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '上机实训方案（Markdown）',
  `slides_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '完整 SlideDeck JSON（含 schemaVersion，权威 IR）',
  `slide_count` int DEFAULT NULL COMMENT '幻灯片页数（IR 拆页后结果；文件未产出也有值）',
  `pptx_url` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'PPT文件路径（当前文件指针）',
  `theme_code` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '生成PPT时使用的主题编码（预览与补渲染按此还原）',
  `status` tinyint DEFAULT '2' COMMENT '状态（1=成功，0=失败，2=生成中）',
  `error_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '错误信息',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_teacher_id` (`teacher_id`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='备课记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- 种子数据: teach_ppt_template
USE `javascene_teach`;
INSERT IGNORE INTO `teach_ppt_template` (`id`, `name`, `description`, `theme_code`, `structure_md`, `is_system`, `teacher_id`, `is_active`, `sort_order`, `create_time`, `update_time`, `deleted`) VALUES (1,'Java标准教学','目录→知识点→代码→总结，适合常规新授课','java-default','# 第X章 章节名\r\n\r\n     Java程序设计基础\r\n\r\n     ---\r\n\r\n     # 本节课内容\r\n\r\n     1. 知识点1（P.xx）\r\n     2. 知识点2（P.xx）\r\n     3. 知识点3（P.xx）\r\n\r\n     ---\r\n\r\n     # 知识点1\r\n\r\n     - 定义：\r\n     - 要点1：\r\n     - 要点2：\r\n\r\n     ---\r\n\r\n     # 代码演示：示例标题\r\n\r\n     ```java\r\n     // 示例代码\r\n     ```\r\n\r\n     - 逐点讲解：\r\n     - 页脚：P.xx\r\n\r\n     ---\r\n\r\n     # 知识点2\r\n\r\n     - 定义：\r\n     - 要点1：\r\n\r\n     ---\r\n\r\n     # 本章小结\r\n\r\n     - 核心回顾\r\n     - 易错提醒',1,NULL,1,1,'2026-10-26 19:17:01','2026-10-26 19:17:01',0),(2,'Java案例驱动','案例→分析→实现→总结，适合实验课/案例课','java-uncover','# 案例：XXX\r\n\r\n     ---\r\n\r\n     # 问题分析\r\n\r\n     - 问题描述：\r\n     - 涉及知识点：\r\n\r\n     ---\r\n\r\n     # 知识点讲解\r\n\r\n     - 核心概念：\r\n\r\n     ---\r\n\r\n     # 代码实现\r\n\r\n     ```java\r\n     // 实现代码\r\n     ```\r\n\r\n     ---\r\n\r\n     # 运行结果\r\n\r\n     - 结果分析：\r\n\r\n     ---\r\n\r\n     # 总结与拓展\r\n\r\n     - 一句话总结\r\n     - 拓展思考',1,NULL,1,2,'2026-10-26 19:17:01','2026-10-26 19:17:01',0),(3,'Java概念对比','概念A vs 概念B 对比表结构，适合易混淆知识点','java-minimal','# 概念A vs 概念B\r\n\r\n     ---\r\n\r\n     # 概念A\r\n\r\n     - 定义：\r\n     - 特征：\r\n\r\n     ---\r\n\r\n     # 概念B\r\n\r\n     - 定义：\r\n     - 特征：\r\n\r\n     ---\r\n\r\n     # 对比表\r\n\r\n     | 对比项 | 概念A | 概念B |\r\n     |--------|-------|-------|\r\n     | 定义 | | |\r\n     | 用途 | | |\r\n     | 场景 | | |\r\n\r\n     ---\r\n\r\n     # 总结\r\n\r\n     - 一句话结论',1,NULL,1,3,'2026-10-26 19:17:01','2026-10-26 19:17:01',0),(4,'Java章节复习课','知识网络→要点回顾→例题→易错点→小测，适合章末复习','java-forest','# 第X章 章节复习\r\n\r\n- 课程名 / 章节号\r\n- 复习范围与目标\r\n\r\n---\r\n\r\n# 知识网络总览\r\n\r\n- 本章知识树：概念 → 语法 → 案例\r\n- 与其他章节的关联\r\n\r\n---\r\n\r\n# 核心知识点回顾\r\n\r\n- 知识点1：一句话定义 + 关键特征\r\n- 知识点2：一句话定义 + 关键特征\r\n- 知识点3：使用场景\r\n\r\n---\r\n\r\n# 典型例题精讲\r\n\r\n```java\r\n// 例题代码\r\n```\r\n\r\n- 解题思路：\r\n- 关键步骤：\r\n\r\n---\r\n\r\n# 易错点梳理\r\n\r\n| 易错点 | 错误写法 | 正确做法 |\r\n|--------|----------|----------|\r\n|  |  |  |\r\n\r\n---\r\n\r\n# 课堂小测\r\n\r\n- 选择题 1：\r\n- 判断题 1：\r\n- 编程题 1：\r\n\r\n---\r\n\r\n# 复习小结与作业\r\n\r\n- 思维导图回顾\r\n- 课后练习范围',1,NULL,1,4,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(5,'Java上机实验课','实验目的→任务评分→原理→操作步骤→参考代码→排错，适合上机实验','java-ocean','# 实验X 实验名称\r\n\r\n- 实验目的：掌握…；理解…\r\n- 实验环境：JDK23 + IDEA\r\n- 建议课时：\r\n\r\n---\r\n\r\n# 实验任务与评分\r\n\r\n- 任务清单：\r\n- 评分标准：功能 / 代码规范 / 实验报告\r\n\r\n---\r\n\r\n# 实验原理与预备知识\r\n\r\n- 涉及 API：\r\n- 关键类图 / 流程图：\r\n\r\n---\r\n\r\n# 操作步骤\r\n\r\n1. 新建工程与包结构\r\n2. 编写核心类\r\n3. 运行与调试验证\r\n\r\n---\r\n\r\n# 参考代码\r\n\r\n```java\r\n// 关键代码片段\r\n```\r\n\r\n- 逐段说明：\r\n\r\n---\r\n\r\n# 常见问题排查\r\n\r\n| 现象 | 可能原因 | 解决方式 |\r\n|------|----------|----------|\r\n|  |  |  |\r\n\r\n---\r\n\r\n# 实验提交与总结\r\n\r\n- 提交内容：源码 + 运行截图 + 实验报告\r\n- 截止时间：\r\n- 小结：',1,NULL,1,5,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(6,'Java习题讲评','原题→思路→参考实现→典型错误→变式，适合作业与试卷讲评','java-sunset','# 习题讲评 X\r\n\r\n- 讲评范围：第X章课后习题\r\n- 总体得分情况：\r\n\r\n---\r\n\r\n# 原题回顾\r\n\r\n- 题目原文要点：\r\n- 考察知识点：\r\n\r\n---\r\n\r\n# 解题思路\r\n\r\n- 分析步骤：\r\n- 关键陷阱：\r\n\r\n---\r\n\r\n# 参考实现\r\n\r\n```java\r\n// 参考代码\r\n```\r\n\r\n- 逐行讲解：\r\n\r\n---\r\n\r\n# 典型错误分析\r\n\r\n- 错误1：现象 / 原因 / 改正\r\n- 错误2：现象 / 原因 / 改正\r\n\r\n---\r\n\r\n# 变式拓展\r\n\r\n- 变式题1：\r\n- 变式题2：\r\n\r\n---\r\n\r\n# 课堂练习与作业\r\n\r\n- 当堂练习：\r\n- 课后订正要求：',1,NULL,1,6,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(7,'Java项目实战','需求→设计→编码→测试→交付→复盘，适合综合项目课与课程设计','java-graphite','# 项目X 项目名称\r\n\r\n- 项目背景与价值\r\n- 技术栈：\r\n\r\n---\r\n\r\n# 需求分析\r\n\r\n- 功能需求：\r\n- 非功能需求：\r\n- 用例图占位：\r\n\r\n---\r\n\r\n# 系统设计\r\n\r\n- 模块划分：\r\n- 核心类设计：\r\n- 数据库表设计：\r\n\r\n---\r\n\r\n# 编码实现\r\n\r\n```java\r\n// 核心模块代码\r\n```\r\n\r\n- 关键实现说明：\r\n\r\n---\r\n\r\n# 测试与调试\r\n\r\n- 单元测试用例：\r\n- 联调问题记录：\r\n\r\n---\r\n\r\n# 部署与交付\r\n\r\n- 构建与运行方式：\r\n- 交付物清单：\r\n\r\n---\r\n\r\n# 项目复盘\r\n\r\n- 亮点：\r\n- 不足与改进：\r\n- 下一步计划：',1,NULL,1,7,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(8,'Java语法速查卡','一卡一主题的语法速查结构，适合课前热身与随查随用','java-candy','# 语法速查：集合框架\r\n\r\n- 一张卡片一个主题\r\n\r\n---\r\n\r\n# List 常用操作\r\n\r\n- 创建与初始化：\r\n- 增删改查：\r\n- 遍历方式：\r\n\r\n---\r\n\r\n# Map 常用操作\r\n\r\n- 创建与初始化：\r\n- 键值操作：\r\n- 遍历方式：\r\n\r\n---\r\n\r\n# 易混 API 对照\r\n\r\n| 场景 | API A | API B |\r\n|------|-------|-------|\r\n|  |  |  |\r\n\r\n---\r\n\r\n# 代码片段速记\r\n\r\n```java\r\n// 一行示范\r\n```\r\n\r\n- 记忆口诀：\r\n\r\n---\r\n\r\n# 一句话总结\r\n\r\n- 用的时候记得：',1,NULL,1,8,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(9,'Java期中串讲','知识脉络→高频考点→题型示例→失分点→模拟练习，适合期中复习','java-ink','# 期中复习串讲\r\n\r\n- 考试范围：\r\n- 题型与分值分布：\r\n\r\n---\r\n\r\n# 前半学期知识脉络\r\n\r\n- 第1~3章：基础语法\r\n- 第4~6章：面向对象\r\n- 第7章：异常与常用类\r\n\r\n---\r\n\r\n# 高频考点精讲\r\n\r\n- 考点1：定义 + 典型考法\r\n- 考点2：定义 + 典型考法\r\n- 考点3：定义 + 典型考法\r\n\r\n---\r\n\r\n# 典型题型示例\r\n\r\n```java\r\n// 示例代码\r\n```\r\n\r\n- 解题模板：\r\n\r\n---\r\n\r\n# 易失分点提醒\r\n\r\n- 语法细节：\r\n- 编程题常见扣分项：\r\n\r\n---\r\n\r\n# 模拟练习\r\n\r\n- 限时练习安排：\r\n- 自测清单：\r\n\r\n---\r\n\r\n# 备考建议\r\n\r\n- 复习顺序：\r\n- 资料推荐：',1,NULL,1,9,'2026-12-02 12:00:00','2026-12-02 12:00:00',0),(10,'Java期末冲刺','知识地图→必考题型→代码模板→真题精练→错题清零，适合期末冲刺','java-dark','# 期末冲刺 X 天计划\r\n\r\n- 剩余天数：\r\n- 冲刺目标：\r\n\r\n---\r\n\r\n# 全学期知识地图\r\n\r\n- 重点章节：\r\n- 次要章节：\r\n- 快速过一遍：\r\n\r\n---\r\n\r\n# 必考题型清单\r\n\r\n- 选择 / 填空：\r\n- 读程序写结果：\r\n- 编程大题：\r\n\r\n---\r\n\r\n# 高频代码模板\r\n\r\n```java\r\n// 常考代码模板\r\n```\r\n\r\n- 模板说明：\r\n\r\n---\r\n\r\n# 真题精练\r\n\r\n- 真题1：考点 / 思路\r\n- 真题2：考点 / 思路\r\n\r\n---\r\n\r\n# 错题清零\r\n\r\n- 个人错题回顾：\r\n- 易错点清单：\r\n\r\n---\r\n\r\n# 考前叮嘱\r\n\r\n- 时间分配：\r\n- 检查清单：',1,NULL,1,10,'2026-12-02 12:00:00','2026-12-02 12:00:00',0);

-- 种子数据: teach_ppt_theme
USE `javascene_teach`;
INSERT IGNORE INTO `teach_ppt_theme` (`id`, `theme_code`, `name`, `description`, `token_json`, `version`, `is_active`, `sort_order`, `deleted`, `update_time`, `create_time`) VALUES (1,'java-default','Java标准教学','白底蓝字，清爽教学风','{"colors":{"bg":"#FFFFFF","surface":"#F0F4F8","accent":"#1A56A0","accentSoft":"#E8F0FA","heading":"#1A56A0","text":"#333333","textMuted":"#666666","border":"#D0D7DE","codeBg":"#2D2D2D","codeText":"#F8F8F2","tableHeaderBg":"#1A56A0","tableHeaderText":"#FFFFFF","danger":"#C7254E","success":"#1E8E5A"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java标准教学","version":1}}',1,1,1,0,'2026-12-02 10:00:00','2026-12-02 10:00:00'),(2,'java-dark','Java暗色演示','黑底白字，投影环境高对比','{"colors":{"bg":"#1E1E1E","surface":"#252526","accent":"#4FC3F7","accentSoft":"#243238","heading":"#4FC3F7","text":"#E8E8E8","textMuted":"#9E9E9E","border":"#3A3A3A","codeBg":"#252526","codeText":"#D4D4D4","tableHeaderBg":"#4FC3F7","tableHeaderText":"#1E1E1E","danger":"#FFCA28","success":"#81D4FA"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java暗色演示","version":1}}',1,1,2,0,'2026-12-02 10:00:00','2026-12-02 10:00:00'),(3,'java-minimal','Java极简','大留白细字重，适合概念对比、严谨学术场合','{"colors":{"bg":"#FAFAFA","surface":"#F0F0F0","accent":"#2C2C2C","accentSoft":"#E5E5E5","heading":"#2C2C2C","text":"#2C2C2C","textMuted":"#888888","border":"#DDDDDD","codeBg":"#FFFFFF","codeText":"#333333","tableHeaderBg":"#2C2C2C","tableHeaderText":"#FFFFFF","danger":"#D63384","success":"#2C2C2C"},"fonts":{"heading":"Noto Serif SC","body":"Noto Serif SC","mono":"Consolas"},"meta":{"name":"Java极简","version":1}}',1,1,3,0,'2026-12-02 10:00:00','2026-12-02 10:00:00'),(4,'java-uncover','Java活泼渐变','紫蓝渐变背景，适合案例驱动、互动课堂','{"colors":{"bg":"#667EEA","surface":"#5A4B8C","accent":"#FFD54F","accentSoft":"#828ECE","heading":"#FFD54F","text":"#FFFFFF","textMuted":"#E0E0E0","border":"#FFFFFF66","codeBg":"#00000059","codeText":"#F8F8F2","tableHeaderBg":"#FFD54F","tableHeaderText":"#5E35B1","danger":"#FFD54F","success":"#FFF3E0"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"gradient":{"from":"#667EEA","to":"#764BA2","angle":135},"meta":{"name":"Java活泼渐变","version":1}}',1,1,4,0,'2026-12-02 10:00:00','2026-12-02 10:00:00'),(5,'java-ocean','Java海洋蓝','深海蓝配青绿点缀，清爽沉稳，适合接口与算法类课程','{"colors":{"bg":"#F2F8FC","surface":"#E0EEF7","accent":"#0E6E8C","accentSoft":"#D6EAF2","heading":"#0B4F6C","text":"#1E3440","textMuted":"#5E7A87","border":"#BFD8E4","codeBg":"#0E2A38","codeText":"#E6F4F9","tableHeaderBg":"#0E6E8C","tableHeaderText":"#FFFFFF","danger":"#C0392B","success":"#2E8B57"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"gradient":{"from":"#EAF6FC","to":"#CFEAF5","angle":135},"meta":{"name":"Java海洋蓝","version":1}}',1,1,5,0,'2026-12-02 12:00:00','2026-12-02 12:00:00'),(6,'java-forest','Java学术绿','森林绿学术风，护眼低刺激，适合复习课与实验报告','{"colors":{"bg":"#F7FBF6","surface":"#E9F3E7","accent":"#2F6B3C","accentSoft":"#DDEEDC","heading":"#1F4D2B","text":"#253428","textMuted":"#5D7062","border":"#C6DAC4","codeBg":"#1C2B20","codeText":"#E8F2E6","tableHeaderBg":"#2F6B3C","tableHeaderText":"#FFFFFF","danger":"#B23A48","success":"#3C8D5A"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java学术绿","version":1}}',1,1,6,0,'2026-12-02 12:00:00','2026-12-02 12:00:00'),(7,'java-sunset','Java暖橙','暖橙渐变，柔和醒目，适合习题讲评与互动课堂','{"colors":{"bg":"#FFF9F2","surface":"#FCEFE1","accent":"#C2571A","accentSoft":"#FBE3CE","heading":"#8A3B0E","text":"#3D2C1F","textMuted":"#8A7360","border":"#EAD5BD","codeBg":"#3A2416","codeText":"#FBEFE2","tableHeaderBg":"#C2571A","tableHeaderText":"#FFFFFF","danger":"#B3261E","success":"#4E7A3A"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"gradient":{"from":"#FFF6EC","to":"#FFDFC2","angle":135},"meta":{"name":"Java暖橙","version":1}}',1,1,7,0,'2026-12-02 12:00:00','2026-12-02 12:00:00'),(8,'java-graphite','Java石墨灰','石墨深灰配琥珀高亮，低眩光高对比，适合机房投影','{"colors":{"bg":"#26272B","surface":"#313338","accent":"#F2B84B","accentSoft":"#3D3E44","heading":"#F2B84B","text":"#E6E7E9","textMuted":"#A6A9AE","border":"#45474D","codeBg":"#1B1C1F","codeText":"#D8DEE6","tableHeaderBg":"#F2B84B","tableHeaderText":"#26272B","danger":"#FF6B6B","success":"#7BD88F"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"meta":{"name":"Java石墨灰","version":1}}',1,1,8,0,'2026-12-02 12:00:00','2026-12-02 12:00:00'),(9,'java-ink','Java水墨纸感','水墨纸感衬线字，书卷气，适合概念串讲与学术场合','{"colors":{"bg":"#F7F3EA","surface":"#EFE8DA","accent":"#8C2F24","accentSoft":"#E7DCCB","heading":"#2B2B2B","text":"#3A352D","textMuted":"#7A7265","border":"#D8CCB8","codeBg":"#2B2B2B","codeText":"#F3ECDD","tableHeaderBg":"#8C2F24","tableHeaderText":"#FBF7EF","danger":"#A62B1F","success":"#4A6B4F"},"fonts":{"heading":"Noto Serif SC","body":"Noto Serif SC","mono":"Consolas"},"gradient":{"from":"#F9F5EC","to":"#EDE3CE","angle":160},"meta":{"name":"Java水墨纸感","version":1}}',1,1,9,0,'2026-12-02 12:00:00','2026-12-02 12:00:00'),(10,'java-candy','Java明亮糖果','明快糖果色，活泼吸睛，适合低年级课堂与语法速查卡片','{"colors":{"bg":"#FFF8FC","surface":"#FFEAF4","accent":"#E5488A","accentSoft":"#FFD9EA","heading":"#A61E63","text":"#3B2733","textMuted":"#866C79","border":"#F2C6DB","codeBg":"#37273F","codeText":"#FDEBF5","tableHeaderBg":"#E5488A","tableHeaderText":"#FFFFFF","danger":"#D7263D","success":"#1FAE8C"},"fonts":{"heading":"Microsoft YaHei","body":"Microsoft YaHei","mono":"Consolas"},"gradient":{"from":"#FFF3FA","to":"#FFD9EA","angle":135},"meta":{"name":"Java明亮糖果","version":1}}',1,1,10,0,'2026-12-02 12:00:00','2026-12-02 12:00:00');
-- ------------------------------------------------------------
-- 数据库: javascene_exam
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_exam` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_exam`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_grading_task` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `homework_id` bigint NOT NULL COMMENT '作业ID（关联 teach_homework）',
  `user_id` bigint NOT NULL COMMENT '提交学生ID',
  `total_score` int DEFAULT '100' COMMENT '作业满分',
  `student_score` int DEFAULT NULL COMMENT '学生总分',
  `score_detail` json DEFAULT NULL COMMENT '单题得分与错误原因，JSON数组',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '批改状态：0=待批改，1=已完成，2=批改失败',
  `retry_count` int NOT NULL DEFAULT '0' COMMENT '已重试次数',
  `override_score` int DEFAULT NULL COMMENT '覆写后总分',
  `override_by` bigint DEFAULT NULL COMMENT '覆写教师ID',
  `override_time` datetime DEFAULT NULL COMMENT '覆写时间',
  `error_message` varchar(2000) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '批改失败原因',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_homework_user` (`homework_id`,`user_id`),
  KEY `idx_deleted` (`deleted`),
  KEY `idx_homework_id` (`homework_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_update_id` (`update_time`,`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业批改任务表（按学生+作业汇总）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_homework_submit` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `homework_id` bigint NOT NULL COMMENT '作业ID（关联teach模块）',
  `user_id` bigint NOT NULL COMMENT '提交学生ID',
  `question_id` bigint NOT NULL COMMENT '题目ID',
  `snapshot_id` bigint NOT NULL DEFAULT '0' COMMENT '作业题目快照ID（teach_homework_question.id）；0=未上报（按题库版本归档）',
  `answer_content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '学生答案（编程题为完整代码）',
  `submit_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_homework_user_question` (`homework_id`,`user_id`,`question_id`),
  KEY `idx_homework_id` (`homework_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_question_id` (`question_id`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='作业提交表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_question` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '题目内容',
  `short_title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '简短题目（一句话概括，列表/卡片展示用）',
  `type` tinyint NOT NULL COMMENT '题型（1=选择，2=填空，3=判断，4=程序阅读，5=编程题，6=简答题）',
  `hints` json DEFAULT NULL COMMENT '阶梯提示，JSON数组',
  `related_question_ids` json DEFAULT NULL COMMENT '相似题ID列表',
  `answer` json NOT NULL COMMENT '标准答案',
  `analysis` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '解析',
  `solution_outline` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '解题思路概述',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `difficulty_config_id` bigint DEFAULT NULL COMMENT '难度配置ID（逻辑外键 exam_question_difficulty_config.id）',
  `difficulty_score` decimal(3,1) DEFAULT NULL COMMENT '原始难度分（1.0-5.0）',
  `cognitive_level` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '认知层次',
  `ability_dimensions` json DEFAULT NULL COMMENT '能力维度',
  `common_mistakes` json DEFAULT NULL COMMENT '常见错误',
  `knowledge_points` json DEFAULT NULL,
  `payload` json NOT NULL COMMENT '题型独有持久化状态（options/requirements/codeFramework/testCases），带 v 版本号',
  `score` int DEFAULT '5' COMMENT '默认分值',
  `weight` decimal(5,2) DEFAULT '1.00' COMMENT '组卷权重',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  `judge_mode` tinyint DEFAULT '1' COMMENT '判题方式：1=AI批改，2=测试用例判题，3=混合',
  `submit_count` int DEFAULT '0' COMMENT '总提交次数',
  `accepted_count` int DEFAULT '0' COMMENT '通过次数',
  `acceptance_rate` decimal(5,2) DEFAULT '0.00' COMMENT '通过率（%）',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_type` (`type`),
  KEY `idx_deleted` (`deleted`),
  KEY `idx_difficulty_config` (`difficulty_config_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='题目表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_question_difficulty_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `code` varchar(64) NOT NULL COMMENT '难度编码，如 basic/medium/hard/custom_001',
  `name` varchar(64) NOT NULL COMMENT '难度名称，如 简单、中等、困难',
  `description` varchar(512) DEFAULT NULL COMMENT '难度说明',
  `example` varchar(512) DEFAULT NULL COMMENT '题目示例',
  `level_order` int NOT NULL DEFAULT '1' COMMENT '难度排序，1最简单',
  `cognitive_levels` json DEFAULT NULL COMMENT '认知层次，如 ["记忆","理解"]',
  `knowledge_point_min` int NOT NULL DEFAULT '1' COMMENT '最少知识点数量',
  `knowledge_point_max` int NOT NULL DEFAULT '1' COMMENT '最多知识点数量',
  `allow_cross_points` tinyint NOT NULL DEFAULT '0' COMMENT '是否允许跨知识点，0否1是',
  `reasoning_steps_min` int NOT NULL DEFAULT '0' COMMENT '最少推理步骤',
  `reasoning_steps_max` int NOT NULL DEFAULT '1' COMMENT '最多推理步骤',
  `code_lines_min` int NOT NULL DEFAULT '0' COMMENT '最少代码行数',
  `code_lines_max` int NOT NULL DEFAULT '5' COMMENT '最多代码行数',
  `question_length_max` int NOT NULL DEFAULT '80' COMMENT '题干最大字数',
  `option_count` int NOT NULL DEFAULT '4' COMMENT '选项数量',
  `distractor_strength` varchar(16) NOT NULL DEFAULT 'low' COMMENT '干扰项强度：low/medium/high',
  `score_min` decimal(4,2) NOT NULL DEFAULT '1.00' COMMENT '难度分下限',
  `score_max` decimal(4,2) NOT NULL DEFAULT '2.00' COMMENT '难度分上限',
  `is_system` tinyint NOT NULL DEFAULT '0' COMMENT '是否系统预设',
  `teacher_id` bigint DEFAULT NULL COMMENT '教师ID，NULL表示系统级,关联user表',
  `chapter_id` bigint DEFAULT NULL COMMENT '绑定章节，NULL表示通用',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '1启用 0禁用',
  `sort_order` int NOT NULL DEFAULT '0',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '是否删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code_teacher_chapter` (`code`,`teacher_id`,`chapter_id`),
  KEY `idx_teacher_chapter` (`teacher_id`,`chapter_id`),
  KEY `idx_status` (`status`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='出题难度配置表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_question_snapshot` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `snapshot_key` varchar(80) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '快照幂等键：H:{questionId}:{fingerprint}（题库版本） 或 P:{questionId}:{teachSnapshotId}（作业发布快照）',
  `snapshot_type` tinyint NOT NULL DEFAULT '1' COMMENT '快照来源：1=题库版本（按内容指纹去重），2=作业发布快照（按 teach 快照ID去重）',
  `question_id` bigint NOT NULL COMMENT '题库题目ID（exam_question.id）',
  `teach_snapshot_id` bigint NOT NULL DEFAULT '0' COMMENT '作业题目快照ID（teach_homework_question.id）；题库来源为 0',
  `fingerprint` char(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '' COMMENT '内容指纹：题干+选项+标准答案的 MD5，用于判断题库题目是否已修订',
  `schema_version` int NOT NULL DEFAULT '1' COMMENT '快照信封版本',
  `short_title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '简短题目快照',
  `question_type` tinyint DEFAULT NULL COMMENT '题型快照：1选择 2填空 3判断 4程序阅读 5编程 6简答',
  `score` int DEFAULT NULL COMMENT '题目分值快照',
  `chapter_id` bigint DEFAULT NULL COMMENT '章节ID快照',
  `difficulty_config_id` bigint DEFAULT NULL COMMENT '难度配置ID快照',
  `snapshot_view` json DEFAULT NULL COMMENT '学生可见渲染包：content/shortTitle/type/options/renderConfig/codeFramework/requirements/hints/score/chapterId/knowledgePoints',
  `snapshot_judge` json DEFAULT NULL COMMENT '判题与解析包：answer/analysis/solutionOutline/testCases/judgeMode。禁止下发学生端',
  `legacy` tinyint NOT NULL DEFAULT '0' COMMENT '1=历史迁移数据，题面按迁移时题库回填，可能已非当时版本',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_snapshot_key` (`snapshot_key`),
  KEY `idx_snapshot_question` (`question_id`),
  KEY `idx_snapshot_type_question` (`snapshot_type`,`question_id`),
  KEY `idx_snapshot_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='题目快照表（一个题目版本一行，错题本/重做共用，跨学生复用）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `exam_wrong_question` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '学生ID',
  `snapshot_id` bigint NOT NULL DEFAULT '0' COMMENT '题目快照ID（exam_question_snapshot.id）',
  `source` tinyint DEFAULT '1' COMMENT '来源：1=作业，2=刷题',
  `wrong_count` int NOT NULL DEFAULT '0' COMMENT '累计错误次数',
  `last_answer` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '最近一次错误答案',
  `mastered` tinyint NOT NULL DEFAULT '0' COMMENT '是否已掌握：0=未掌握，1=已掌握',
  `last_wrong_time` datetime DEFAULT NULL COMMENT '最近答错时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_snapshot_source` (`user_id`,`snapshot_id`,`source`),
  KEY `idx_deleted` (`deleted`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_wrong_user_time` (`user_id`,`last_wrong_time`),
  KEY `idx_wrong_snapshot` (`snapshot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='错题归档表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- 种子数据: exam_question_difficulty_config
USE `javascene_exam`;
INSERT IGNORE INTO `exam_question_difficulty_config` (`id`, `code`, `name`, `description`, `example`, `level_order`, `cognitive_levels`, `knowledge_point_min`, `knowledge_point_max`, `allow_cross_points`, `reasoning_steps_min`, `reasoning_steps_max`, `code_lines_min`, `code_lines_max`, `question_length_max`, `option_count`, `distractor_strength`, `score_min`, `score_max`, `is_system`, `teacher_id`, `chapter_id`, `status`, `sort_order`, `create_time`, `update_time`, `deleted`) VALUES (1,'basic','简单','考查基础概念','下列关于类的说法正确的是？',1,'[\"记忆\", \"理解\"]',1,1,0,0,1,0,5,80,4,'low',1.00,2.00,1,NULL,NULL,1,1,'2026-09-24 17:44:13','2026-09-24 17:44:13',0),(2,'intermediate','进阶','考查概念应用','编写方法实现两个整数交换后返回',2,'[\"理解\", \"应用\"]',1,2,1,1,3,3,15,150,4,'medium',2.00,4.00,1,NULL,NULL,1,2,'2026-09-24 17:44:13','2026-09-24 17:44:13',0),(3,'advanced','拔高','考查综合设计','设计一个包含继承与多态的类层次',3,'[\"分析\", \"评价\"]',2,3,1,3,6,15,40,300,5,'high',4.00,6.00,1,NULL,NULL,1,3,'2026-09-24 17:44:13','2026-09-24 17:44:13',0);

-- ------------------------------------------------------------
-- 数据库: javascene_knowledge
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_knowledge` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_knowledge`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_chapter` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `course_id` bigint DEFAULT NULL COMMENT '所属课程ID',
  `parent_id` bigint DEFAULT '0' COMMENT '父章节ID（0表示顶级章）',
  `chapter_code` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '章节编号（如 3.2）',
  `top_chapter_code` bigint DEFAULT NULL COMMENT '所属大章',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '章节标题',
  `level` tinyint NOT NULL DEFAULT '1' COMMENT '层级',
  `sort_order` int DEFAULT '0' COMMENT '排序序号',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '章节简介',
  `summary` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0=未删，1=已删）',
  PRIMARY KEY (`id`),
  KEY `idx_parent_id` (`parent_id`),
  KEY `idx_course_id` (`course_id`),
  KEY `idx_delete_flag` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教材章节表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_code_snippet` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID（关联章节表）',
  `title` varchar(255) DEFAULT NULL COMMENT '代码段标题，如"数组的三种初始化方式"',
  `code` text NOT NULL COMMENT '纯代码内容，无讲解',
  `is_key_example` tinyint(1) DEFAULT '0' COMMENT '是否为重点案例',
  `page` int DEFAULT NULL COMMENT '教材页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_deleted` (`chapter_id`,`deleted`),
  KEY `idx_chapter_key_deleted` (`chapter_id`,`is_key_example`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教材代码片段表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_concept` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID（关联章节表）',
  `name` varchar(255) NOT NULL COMMENT '概念名称，如"数组的初始化"',
  `definition` text COMMENT '概念定义',
  `difficulty` tinyint DEFAULT '1' COMMENT '难度: 1-基础, 2-进阶, 3-拔高',
  `page` int DEFAULT NULL COMMENT '教材页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_deleted` (`chapter_id`,`deleted`),
  KEY `idx_name_deleted` (`name`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教材核心概念表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_content` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `knowledge_point_id` bigint DEFAULT NULL COMMENT '关联知识点ID（可为空）',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '教材原文摘录',
  `content_type` tinyint DEFAULT '1' COMMENT '类型（1=概念定义，2=例题，3=代码案例，4=习题）',
  `page` int DEFAULT NULL COMMENT '页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `dify_document_id` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Dify知识库文档ID（关联外部）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0=未删，1=已删）',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_knowledge_point_id` (`knowledge_point_id`),
  KEY `idx_content_type` (`content_type`),
  KEY `idx_deleted` (`deleted`),
  FULLTEXT KEY `ft_content` (`content`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教材原文内容表（AI检索用）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_difficult_point` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID（关联章节表）',
  `description` text NOT NULL COMMENT '重难点描述，如"数组下标越界的本质"',
  `type` tinyint DEFAULT '1' COMMENT '类型: 1-易错, 2-高频考点, 3-概念辨析',
  `page` int DEFAULT NULL COMMENT '教材页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_deleted` (`chapter_id`,`deleted`),
  KEY `idx_chapter_type_deleted` (`chapter_id`,`type`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教材重难点表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_exercise` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '章节ID（关联章节表）',
  `question` text NOT NULL COMMENT '题目内容',
  `answer` text COMMENT '标准答案',
  `difficulty` tinyint DEFAULT '1' COMMENT '难度: 1-基础, 2-进阶, 3-拔高',
  `knowledge_point` varchar(100) DEFAULT NULL COMMENT '关联知识点名称',
  `page` int DEFAULT NULL COMMENT '教材页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除: 0-未删除, 1-已删除',
  `create_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_deleted` (`chapter_id`,`deleted`),
  KEY `idx_chapter_difficulty_deleted` (`chapter_id`,`difficulty`,`deleted`),
  KEY `idx_knowledge_point_deleted` (`knowledge_point`,`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='教材课后习题表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_keyword` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint DEFAULT NULL COMMENT '关联章节ID（NULL表示全局关键词）',
  `knowledge_point_id` bigint DEFAULT NULL COMMENT '关联知识点ID（可为空）',
  `keyword` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '关键词（如 继承、多态）',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关键词释义/说明',
  `page` int DEFAULT NULL COMMENT '教材页码',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `synonyms` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '同义词（逗号分隔，如：封装,信息隐藏）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0=未删，1=已删）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_keyword` (`keyword`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_deleted` (`deleted`),
  KEY `idx_point_id` (`knowledge_point_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教材关键词表（AI校验用）';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_point` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '知识点名称',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '知识点描述/定义（从教材摘录）',
  `difficulty` tinyint DEFAULT '1' COMMENT '难度（1=了解，2=理解，3=掌握，4=重难点）',
  `keyword` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关键词（逗号分隔，如：封装,信息隐藏）',
  `page_ref` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '教材页码（如 P.123-125）',
  `page_order` int NOT NULL DEFAULT '0' COMMENT '同一页内顺序（数字越小越靠前）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除（0=未删，1=已删）',
  PRIMARY KEY (`id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_difficulty` (`difficulty`),
  KEY `idx_deleted` (`deleted`),
  FULLTEXT KEY `ft_keyword` (`keyword`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='教材知识点表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_upload_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `dataset_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'Dify知识库ID',
  `document_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Dify文档ID（上传成功后填充）',
  `batch` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Dify批次标识（用于查询索引状态）',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `chapter_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '章节名称（冗余，便于查询）',
  `file_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '原始文件名',
  `file_size` bigint DEFAULT '0' COMMENT '文件大小（字节）',
  `file_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '文件类型：txt/md/pdf/docx',
  `upload_type` tinyint NOT NULL DEFAULT '1' COMMENT '上传类型：1=新增，2=更新',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '状态：0=处理中，1=成功，2=失败',
  `total_segments` int DEFAULT '0' COMMENT '生成的分段总数',
  `completed_segments` int DEFAULT '0' COMMENT '已完成的分段数',
  `error_msg` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '失败原因',
  `upload_by` bigint NOT NULL COMMENT '上传人ID（关联 sys_user.id）',
  `upload_by_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '上传人姓名（冗余）',
  `upload_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '上传时间',
  `finish_time` datetime DEFAULT NULL COMMENT '处理完成时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_dataset_id` (`dataset_id`),
  KEY `idx_document_id` (`document_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_upload_by` (`upload_by`),
  KEY `idx_status` (`status`),
  KEY `idx_upload_time` (`upload_time`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识库上传记录表';
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `knowledge_weight_config` (
  `id` bigint NOT NULL COMMENT '主键ID',
  `chapter_id` bigint NOT NULL COMMENT '关联章节ID',
  `knowledge_point_id` bigint NOT NULL COMMENT '关联知识点ID',
  `weight` decimal(5,2) NOT NULL DEFAULT '1.00' COMMENT '权重值（1.00-5.00）',
  `base_question_count` int DEFAULT '1' COMMENT '基础出题数量',
  `max_question_count` int DEFAULT '5' COMMENT '最大出题数量',
  `difficulty_distribution` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT '30,50,20' COMMENT '难度分布百分比',
  `is_active` tinyint DEFAULT '1' COMMENT '是否启用（1=启用，0=禁用）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_chapter_point` (`chapter_id`,`knowledge_point_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_weight` (`weight` DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='知识点权重配置表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- ------------------------------------------------------------
-- 数据库: javascene_knowledge（qa_record 归 knowledge；javascene_agent_qa 已废弃）
-- ------------------------------------------------------------
USE `javascene_knowledge`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `qa_record` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '学生ID',
  `chapter_id` bigint DEFAULT NULL COMMENT '章节ID',
  `session_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '会话ID（一次完整对话的唯一标识）',
  `round_no` int NOT NULL DEFAULT '1' COMMENT '轮次序号（同一session内从1递增）',
  `question` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '学生问题',
  `answer` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT 'AI回答',
  `knowledge_points` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT '关联知识点（逗号分隔）',
  `reference_text` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci COMMENT '教材原文引用',
  `is_textbook_match` tinyint DEFAULT '1' COMMENT '是否匹配教材：1=是，0=否（超纲）',
  `dify_message_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci DEFAULT NULL COMMENT 'Dify消息ID',
  `tokens_used` int DEFAULT '0' COMMENT '消耗token数',
  `response_time` int DEFAULT '0' COMMENT '响应耗时（毫秒）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_chapter_id` (`chapter_id`),
  KEY `idx_session_id` (`session_id`),
  UNIQUE KEY `uk_session_round` (`session_id`,`round_no`),
  KEY `idx_create_time` (`create_time`),
  KEY `idx_deleted` (`deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='学生问答记录表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- ------------------------------------------------------------
-- 数据库: javascene_dialogue
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS `javascene_dialogue` DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;
USE `javascene_dialogue`;

/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE IF NOT EXISTS `intent_draft` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `draft_intent_type` varchar(32) NOT NULL COMMENT 'AI推测的意图类型',
  `draft_template_text` json NOT NULL COMMENT 'AI生成的模板问法',
  `original_user_query` varchar(500) NOT NULL COMMENT '触发该建议的用户原始问句',
  `status` tinyint DEFAULT '0' COMMENT '0-待审核, 1-已批准(已入库), 2-已拒绝',
  `created_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `reviewed_time` datetime DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

-- ============================================================
-- 系统模板补充 structure_json（页面编排 v2：四区 + 卡片，含 HEX 写入语句）
-- ============================================================

USE `javascene_teach`;

UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202264353463326163662d393561332d343966342d383939662d323838303166663763376563222c20227a6f6e65223a202248454144222c20226b696e64223a2022434f564552222c20227469746c65223a2022e7acac58e7aba020e7aba0e88a82e5908d222c2022626f6479223a20224a617661e7a88be5ba8fe8aebee8aea1e59fbae7a180227d2c207b226964223a202238663037363831362d356366302d343738362d616262322d623635663162366362366631222c20227a6f6e65223a202248454144222c20226b696e64223a20224147454e4441222c20227469746c65223a2022e69cace88a82e8afbee58685e5aeb9222c2022626f6479223a2022312e20e79fa5e8af86e782b931efbc88502e7878efbc895c6e2020202020322e20e79fa5e8af86e782b932efbc88502e7878efbc895c6e2020202020332e20e79fa5e8af86e782b933efbc88502e7878efbc89227d2c207b226964223a202239643037633338322d616562352d343539322d626663662d373532396266656338356338222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e79fa5e8af86e782b931222c2022626f6479223a20222d20e5ae9ae4b989efbc9a5c6e20202020202d20e8a681e782b931efbc9a5c6e20202020202d20e8a681e782b932efbc9a227d2c207b226964223a202266396336303637332d363935662d343330382d393039322d633139626636343533373235222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e4bba3e7a081e6bc94e7a4baefbc9ae7a4bae4be8be6a087e9a298222c2022626f6479223a20226060606a6176615c6e20202020202f2f20e7a4bae4be8be4bba3e7a0815c6e20202020206060605c6e5c6e20202020202d20e98090e782b9e8aeb2e8a7a3efbc9a5c6e20202020202d20e9a1b5e8849aefbc9a502e7878227d2c207b226964223a202263663637326133322d393264652d343961392d626132632d353934646337333633346264222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e79fa5e8af86e782b932222c2022626f6479223a20222d20e5ae9ae4b989efbc9a5c6e20202020202d20e8a681e782b931efbc9a227d2c207b226964223a202266376338643235662d316433642d343334322d386434632d323638383532616539666330222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e69cace7aba0e5b08fe7bb93222c2022626f6479223a20222d20e6a0b8e5bf83e59b9ee9a1be5c6e20202020202d20e69893e99499e68f90e98692227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 1 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202230363734353136392d646266632d343562392d623838612d333032373039386239343431222c20227a6f6e65223a202248454144222c20226b696e64223a202243415345222c20227469746c65223a2022e6a188e4be8befbc9a585858222c2022626f6479223a2022227d2c207b226964223a202263643965626133652d663530622d343033392d396464642d333464366461346461653430222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022494e54524f222c20227469746c65223a2022e997aee9a298e58886e69e90222c2022626f6479223a20222d20e997aee9a298e68f8fe8bfb0efbc9a5c6e20202020202d20e6b689e58f8ae79fa5e8af86e782b9efbc9a227d2c207b226964223a202236646664653535312d393631302d346335322d616565652d383938616538363533373362222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e79fa5e8af86e782b9e8aeb2e8a7a3222c2022626f6479223a20222d20e6a0b8e5bf83e6a682e5bfb5efbc9a227d2c207b226964223a202235326562626237352d353962312d343363352d613832312d656338346130643032366466222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e4bba3e7a081e5ae9ee78eb0222c2022626f6479223a20226060606a6176615c6e20202020202f2f20e5ae9ee78eb0e4bba3e7a0815c6e2020202020606060227d2c207b226964223a202266646165306333342d393931322d346563622d393434612d663835313535326138666435222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e8bf90e8a18ce7bb93e69e9c222c2022626f6479223a20222d20e7bb93e69e9ce58886e69e90efbc9a227d2c207b226964223a202231346634363638362d643961642d343230372d383238352d663531356365353166336636222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e680bbe7bb93e4b88ee68b93e5b195222c2022626f6479223a20222d20e4b880e58fa5e8af9de680bbe7bb935c6e20202020202d20e68b93e5b195e6809de88083227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 2 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202234646461663638632d636330322d346665332d616339352d316433353339343564636462222c20227a6f6e65223a202248454144222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6a682e5bfb54120767320e6a682e5bfb542222c2022626f6479223a2022227d2c207b226964223a202233643765643864312d623431322d343535632d613438622d643635313438383066393362222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6a682e5bfb541222c2022626f6479223a20222d20e5ae9ae4b989efbc9a5c6e20202020202d20e789b9e5be81efbc9a227d2c207b226964223a202235633933643666342d636539622d343863632d626366352d663361653438376362313430222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6a682e5bfb542222c2022626f6479223a20222d20e5ae9ae4b989efbc9a5c6e20202020202d20e789b9e5be81efbc9a227d2c207b226964223a202238363332633432392d653137302d346462632d616232632d643062626262333239386365222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4d50415245222c20227469746c65223a2022e5afb9e6af94e8a1a8222c2022626f6479223a20227c20e5afb9e6af94e9a1b9207c20e6a682e5bfb541207c20e6a682e5bfb542207c5c6e20202020207c2d2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d7c5c6e20202020207c20e5ae9ae4b989207c207c207c5c6e20202020207c20e794a8e98094207c207c207c5c6e20202020207c20e59cbae699af207c207c207c227d2c207b226964223a202238613734646466642d626364352d343832662d396230392d356264356330626334663361222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e680bbe7bb93222c2022626f6479223a20222d20e4b880e58fa5e8af9de7bb93e8aeba227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 3 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202233323636333064312d316437372d343262302d626438302d323931656532633830353131222c20227a6f6e65223a202248454144222c20226b696e64223a2022434f564552222c20227469746c65223a2022e7acac58e7aba020e7aba0e88a82e5a48de4b9a0222c2022626f6479223a20222d20e8afbee7a88be5908d202f20e7aba0e88a82e58fb75c6e2d20e5a48de4b9a0e88c83e59bb4e4b88ee79baee6a087227d2c207b226964223a202232623436643635652d393961302d343734362d393166352d383464613935363865373461222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e79fa5e8af86e7bd91e7bb9ce680bbe8a788222c2022626f6479223a20222d20e69cace7aba0e79fa5e8af86e6a091efbc9ae6a682e5bfb520e2869220e8afade6b39520e2869220e6a188e4be8b5c6e2d20e4b88ee585b6e4bb96e7aba0e88a82e79a84e585b3e88194227d2c207b226964223a202261656362636663332d323535362d346232302d623035372d623164643431316463613064222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6a0b8e5bf83e79fa5e8af86e782b9e59b9ee9a1be222c2022626f6479223a20222d20e79fa5e8af86e782b931efbc9ae4b880e58fa5e8af9de5ae9ae4b989202b20e585b3e994aee789b9e5be815c6e2d20e79fa5e8af86e782b932efbc9ae4b880e58fa5e8af9de5ae9ae4b989202b20e585b3e994aee789b9e5be815c6e2d20e79fa5e8af86e782b933efbc9ae4bdbfe794a8e59cbae699af227d2c207b226964223a202265643463393831382d363738622d346633342d623837312d326364643836383166663834222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e585b8e59e8be4be8be9a298e7b2bee8aeb2222c2022626f6479223a20226060606a6176615c6e2f2f20e4be8be9a298e4bba3e7a0815c6e6060605c6e5c6e2d20e8a7a3e9a298e6809de8b7afefbc9a5c6e2d20e585b3e994aee6ada5e9aaa4efbc9a227d2c207b226964223a202235383439363464352d656534312d346236612d393966612d323936353133363135643536222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a20224d495354414b45222c20227469746c65223a2022e69893e99499e782b9e6a2b3e79086222c2022626f6479223a20227c20e69893e99499e782b9207c20e99499e8afafe58699e6b395207c20e6ada3e7a1aee5819ae6b395207c5c6e7c2d2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d2d2d2d7c5c6e7c20207c20207c20207c227d2c207b226964223a202234366637383263312d343732382d343962612d613238612d393935393738356138323666222c20227a6f6e65223a2022494e5445524c554445222c20226b696e64223a20225155495a222c20227469746c65223a2022e8afbee5a082e5b08fe6b58b222c2022626f6479223a20222d20e98089e68ba9e9a2982031efbc9a5c6e2d20e588a4e696ade9a2982031efbc9a5c6e2d20e7bc96e7a88be9a2982031efbc9a227d2c207b226964223a202235343335313436662d326130632d346464652d616462652d623330393361333235616538222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e5a48de4b9a0e5b08fe7bb93e4b88ee4bd9ce4b89a222c2022626f6479223a20222d20e6809de7bbb4e5afbce59bbee59b9ee9a1be5c6e2d20e8afbee5908ee7bb83e4b9a0e88c83e59bb4227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 4 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202236663934616136612d313265332d343266302d613339352d623865363266656562616264222c20227a6f6e65223a202248454144222c20226b696e64223a2022434f564552222c20227469746c65223a2022e5ae9ee9aa8c5820e5ae9ee9aa8ce5908de7a7b0222c2022626f6479223a20222d20e5ae9ee9aa8ce79baee79a84efbc9ae68e8ce68fa1e280a6efbc9be79086e8a7a3e280a65c6e2d20e5ae9ee9aa8ce78eafe5a283efbc9a4a444b3233202b20494445415c6e2d20e5bbbae8aeaee8afbee697b6efbc9a227d2c207b226964223a202265333630383738392d643564392d346263612d623666652d363331616561656238636461222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a202243415345222c20227469746c65223a2022e5ae9ee9aa8ce4bbbbe58aa1e4b88ee8af84e58886222c2022626f6479223a20222d20e4bbbbe58aa1e6b885e58d95efbc9a5c6e2d20e8af84e58886e6a087e58786efbc9ae58a9fe883bd202f20e4bba3e7a081e8a784e88c83202f20e5ae9ee9aa8ce68aa5e5918a227d2c207b226964223a202230333761636364352d633437312d343032612d613634352d323262373839333662626535222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e5ae9ee9aa8ce58e9fe79086e4b88ee9a284e5a487e79fa5e8af86222c2022626f6479223a20222d20e6b689e58f8a20415049efbc9a5c6e2d20e585b3e994aee7b1bbe59bbe202f20e6b581e7a88be59bbeefbc9a227d2c207b226964223a202261386534363435632d663066362d343031322d393139332d373136323836323739616437222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6938de4bd9ce6ada5e9aaa4222c2022626f6479223a2022312e20e696b0e5bbbae5b7a5e7a88be4b88ee58c85e7bb93e69e845c6e322e20e7bc96e58699e6a0b8e5bf83e7b1bb5c6e332e20e8bf90e8a18ce4b88ee8b083e8af95e9aa8ce8af81227d2c207b226964223a202233316537376337622d363762372d343231372d613561352d613637373138613564376530222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e58f82e88083e4bba3e7a081222c2022626f6479223a20226060606a6176615c6e2f2f20e585b3e994aee4bba3e7a081e78987e6aeb55c6e6060605c6e5c6e2d20e98090e6aeb5e8afb4e6988eefbc9a227d2c207b226964223a202233636165363830332d383333622d346263662d613164312d323035623638326332623861222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022494e54524f222c20227469746c65223a2022e5b8b8e8a781e997aee9a298e68e92e69fa5222c2022626f6479223a20227c20e78eb0e8b1a1207c20e58fafe883bde58e9fe59ba0207c20e8a7a3e586b3e696b9e5bc8f207c5c6e7c2d2d2d2d2d2d7c2d2d2d2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d2d2d2d7c5c6e7c20207c20207c20207c227d2c207b226964223a202264666239613166622d303563332d343130382d393431302d616139623561636331306632222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e5ae9ee9aa8ce68f90e4baa4e4b88ee680bbe7bb93222c2022626f6479223a20222d20e68f90e4baa4e58685e5aeb9efbc9ae6ba90e7a081202b20e8bf90e8a18ce688aae59bbe202b20e5ae9ee9aa8ce68aa5e5918a5c6e2d20e688aae6ada2e697b6e997b4efbc9a5c6e2d20e5b08fe7bb93efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 5 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202238623263616264312d383937652d346361392d383339372d386135393938353937633539222c20227a6f6e65223a202248454144222c20226b696e64223a20225155495a222c20227469746c65223a2022e4b9a0e9a298e8aeb2e8af842058222c2022626f6479223a20222d20e8aeb2e8af84e88c83e59bb4efbc9ae7acac58e7aba0e8afbee5908ee4b9a0e9a2985c6e2d20e680bbe4bd93e5be97e58886e68385e586b5efbc9a227d2c207b226964223a202235343232653461622d333735622d343766652d396432332d383939303230653362646362222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e58e9fe9a298e59b9ee9a1be222c2022626f6479223a20222d20e9a298e79baee58e9fe69687e8a681e782b9efbc9a5c6e2d20e88083e5af9fe79fa5e8af86e782b9efbc9a227d2c207b226964223a202234363834616536622d343265652d346566352d396661632d386165326536343734316265222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e8a7a3e9a298e6809de8b7af222c2022626f6479223a20222d20e58886e69e90e6ada5e9aaa4efbc9a5c6e2d20e585b3e994aee999b7e998b1efbc9a227d2c207b226964223a202266353637636366662d386463362d346166332d383139322d636162666565396366623763222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e58f82e88083e5ae9ee78eb0222c2022626f6479223a20226060606a6176615c6e2f2f20e58f82e88083e4bba3e7a0815c6e6060605c6e5c6e2d20e98090e8a18ce8aeb2e8a7a3efbc9a227d2c207b226964223a202266666532393362392d343663392d343931662d393063322d353036653937333862666538222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e585b8e59e8be99499e8afafe58886e69e90222c2022626f6479223a20222d20e99499e8afaf31efbc9ae78eb0e8b1a1202f20e58e9fe59ba0202f20e694b9e6ada35c6e2d20e99499e8afaf32efbc9ae78eb0e8b1a1202f20e58e9fe59ba0202f20e694b9e6ada3227d2c207b226964223a202262313633393062342d303462662d343738652d623363342d663763353838363737356262222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e58f98e5bc8fe68b93e5b195222c2022626f6479223a20222d20e58f98e5bc8fe9a29831efbc9a5c6e2d20e58f98e5bc8fe9a29832efbc9a227d2c207b226964223a202238393039306432652d626532632d343836612d393462622d646633343365393434626661222c20227a6f6e65223a2022494e5445524c554445222c20226b696e64223a20225155495a222c20227469746c65223a2022e8afbee5a082e7bb83e4b9a0e4b88ee4bd9ce4b89a222c2022626f6479223a20222d20e5bd93e5a082e7bb83e4b9a0efbc9a5c6e2d20e8afbee5908ee8aea2e6ada3e8a681e6b182efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 6 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202266383837653665322d326566392d343333352d383038612d643639343866376261356235222c20227a6f6e65223a202248454144222c20226b696e64223a202243415345222c20227469746c65223a2022e9a1b9e79bae5820e9a1b9e79baee5908de7a7b0222c2022626f6479223a20222d20e9a1b9e79baee8838ce699afe4b88ee4bbb7e580bc5c6e2d20e68a80e69cafe6a088efbc9a227d2c207b226964223a202235616266346135362d633862352d343037382d383335652d396630333864326634326530222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e99c80e6b182e58886e69e90222c2022626f6479223a20222d20e58a9fe883bde99c80e6b182efbc9a5c6e2d20e99d9ee58a9fe883bde99c80e6b182efbc9a5c6e2d20e794a8e4be8be59bbee58da0e4bd8defbc9a227d2c207b226964223a202265633761626661622d653336352d346537322d613631382d336162313237313035373065222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e7b3bbe7bb9fe8aebee8aea1222c2022626f6479223a20222d20e6a8a1e59d97e58892e58886efbc9a5c6e2d20e6a0b8e5bf83e7b1bbe8aebee8aea1efbc9a5c6e2d20e695b0e68daee5ba93e8a1a8e8aebee8aea1efbc9a227d2c207b226964223a202237393139633831322d393038662d343666352d616133322d363166343261653866373763222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e7bc96e7a081e5ae9ee78eb0222c2022626f6479223a20226060606a6176615c6e2f2f20e6a0b8e5bf83e6a8a1e59d97e4bba3e7a0815c6e6060605c6e5c6e2d20e585b3e994aee5ae9ee78eb0e8afb4e6988eefbc9a227d2c207b226964223a202233613463656466322d353461392d343934392d613462362d633730623261393135613162222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e6b58be8af95e4b88ee8b083e8af95222c2022626f6479223a20222d20e58d95e58583e6b58be8af95e794a8e4be8befbc9a5c6e2d20e88194e8b083e997aee9a298e8aeb0e5bd95efbc9a227d2c207b226964223a202264363036623165362d323630302d346161332d393233622d633036353339386435343663222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e983a8e7bdb2e4b88ee4baa4e4bb98222c2022626f6479223a20222d20e69e84e5bbbae4b88ee8bf90e8a18ce696b9e5bc8fefbc9a5c6e2d20e4baa4e4bb98e789a9e6b885e58d95efbc9a227d2c207b226964223a202233346535613661612d373962332d343037352d616137362d336633303131633937613038222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a202243415345222c20227469746c65223a2022e9a1b9e79baee5a48de79b98222c2022626f6479223a20222d20e4baaee782b9efbc9a5c6e2d20e4b88de8b6b3e4b88ee694b9e8bf9befbc9a5c6e2d20e4b88be4b880e6ada5e8aea1e58892efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 7 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202232643232633231322d366337382d343532352d616433652d633662366431623439353861222c20227a6f6e65223a202248454144222c20226b696e64223a202252554c45222c20227469746c65223a2022e8afade6b395e9809fe69fa5efbc9ae99b86e59088e6a186e69eb6222c2022626f6479223a20222d20e4b880e5bca0e58da1e78987e4b880e4b8aae4b8bbe9a298227d2c207b226964223a202232393530333138652d326564332d343831652d393564312d336466306231366331373165222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a20224c69737420e5b8b8e794a8e6938de4bd9c222c2022626f6479223a20222d20e5889be5bbbae4b88ee5889de5a78be58c96efbc9a5c6e2d20e5a29ee588a0e694b9e69fa5efbc9a5c6e2d20e9818de58e86e696b9e5bc8fefbc9a227d2c207b226964223a202236383263306135642d626436612d343765342d616164612d396435383530666166373638222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a20224d617020e5b8b8e794a8e6938de4bd9c222c2022626f6479223a20222d20e5889be5bbbae4b88ee5889de5a78be58c96efbc9a5c6e2d20e994aee580bce6938de4bd9cefbc9a5c6e2d20e9818de58e86e696b9e5bc8fefbc9a227d2c207b226964223a202239613365613736362d316237622d343531332d396266662d373063316362366637353462222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4d50415245222c20227469746c65223a2022e69893e6b7b72041504920e5afb9e785a7222c2022626f6479223a20227c20e59cbae699af207c204150492041207c204150492042207c5c6e7c2d2d2d2d2d2d7c2d2d2d2d2d2d2d7c2d2d2d2d2d2d2d7c5c6e7c20207c20207c20207c227d2c207b226964223a202231343563346133622d306237662d343563642d616664372d643632343962396335663935222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e4bba3e7a081e78987e6aeb5e9809fe8aeb0222c2022626f6479223a20226060606a6176615c6e2f2f20e4b880e8a18ce7a4bae88c835c6e6060605c6e5c6e2d20e8aeb0e5bf86e58fa3e8af80efbc9a227d2c207b226964223a202236383634643431302d363138372d346134342d623864372d623863646537633962623630222c20227a6f6e65223a20225441494c222c20226b696e64223a202253554d4d415259222c20227469746c65223a2022e4b880e58fa5e8af9de680bbe7bb93222c2022626f6479223a20222d20e794a8e79a84e697b6e58099e8aeb0e5be97efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 8 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202263633661656430652d323639382d343164372d386266652d316131323639306635323230222c20227a6f6e65223a202248454144222c20226b696e64223a2022434f564552222c20227469746c65223a2022e69c9fe4b8ade5a48de4b9a0e4b8b2e8aeb2222c2022626f6479223a20222d20e88083e8af95e88c83e59bb4efbc9a5c6e2d20e9a298e59e8be4b88ee58886e580bce58886e5b883efbc9a227d2c207b226964223a202236633064376163662d656635642d346130382d626237372d666331303031653763323136222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e5898de58d8ae5ada6e69c9fe79fa5e8af86e88489e7bb9c222c2022626f6479223a20222d20e7acac317e33e7aba0efbc9ae59fbae7a180e8afade6b3955c6e2d20e7acac347e36e7aba0efbc9ae99da2e59091e5afb9e8b1a15c6e2d20e7acac37e7aba0efbc9ae5bc82e5b8b8e4b88ee5b8b8e794a8e7b1bb227d2c207b226964223a202231353466313736372d613638302d346166382d393965362d353934663163666631636165222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e9ab98e9a291e88083e782b9e7b2bee8aeb2222c2022626f6479223a20222d20e88083e782b931efbc9ae5ae9ae4b989202b20e585b8e59e8be88083e6b3955c6e2d20e88083e782b932efbc9ae5ae9ae4b989202b20e585b8e59e8be88083e6b3955c6e2d20e88083e782b933efbc9ae5ae9ae4b989202b20e585b8e59e8be88083e6b395227d2c207b226964223a202234373639663932362d383332342d346162622d393034662d383636316665613037666438222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e585b8e59e8be9a298e59e8be7a4bae4be8b222c2022626f6479223a20226060606a6176615c6e2f2f20e7a4bae4be8be4bba3e7a0815c6e6060605c6e5c6e2d20e8a7a3e9a298e6a8a1e69dbfefbc9a227d2c207b226964223a202263646637643063382d303139312d346361652d626233352d663431343731616339323535222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e69893e5a4b1e58886e782b9e68f90e98692222c2022626f6479223a20222d20e8afade6b395e7bb86e88a82efbc9a5c6e2d20e7bc96e7a88be9a298e5b8b8e8a781e689a3e58886e9a1b9efbc9a227d2c207b226964223a202232373461363338332d623938342d346263322d626237362d376630346538616131656437222c20227a6f6e65223a2022494e5445524c554445222c20226b696e64223a20225155495a222c20227469746c65223a2022e6a8a1e68b9fe7bb83e4b9a0222c2022626f6479223a20222d20e99990e697b6e7bb83e4b9a0e5ae89e68e92efbc9a5c6e2d20e887aae6b58be6b885e58d95efbc9a227d2c207b226964223a202232313234613931372d623434392d343762362d626238392d373666646431313865663838222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e5a487e88083e5bbbae8aeae222c2022626f6479223a20222d20e5a48de4b9a0e9a1bae5ba8fefbc9a5c6e2d20e8b584e69699e68ea8e88d90efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 9 AND `is_system` = 1;
UPDATE `teach_ppt_template` SET `structure_json` = CAST(CONVERT(X'7b2276657273696f6e223a20322c20226361726473223a205b7b226964223a202264353535333637322d383661322d346132652d383231652d626336616436353039323339222c20227a6f6e65223a202248454144222c20226b696e64223a2022434f564552222c20227469746c65223a2022e69c9fe69cabe586b2e588ba205820e5a4a9e8aea1e58892222c2022626f6479223a20222d20e589a9e4bd99e5a4a9e695b0efbc9a5c6e2d20e586b2e588bae79baee6a087efbc9a227d2c207b226964223a202261393033383133322d323666642d343664382d623131652d313330653464616563323932222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e585a8e5ada6e69c9fe79fa5e8af86e59cb0e59bbe222c2022626f6479223a20222d20e9878de782b9e7aba0e88a82efbc9a5c6e2d20e6aca1e8a681e7aba0e88a82efbc9a5c6e2d20e5bfabe9809fe8bf87e4b880e9818defbc9a227d2c207b226964223a202265356265323336302d376461632d343066372d613330612d313332356231373237386662222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e5bf85e88083e9a298e59e8be6b885e58d95222c2022626f6479223a20222d20e98089e68ba9202f20e5a1abe7a9baefbc9a5c6e2d20e8afbbe7a88be5ba8fe58699e7bb93e69e9cefbc9a5c6e2d20e7bc96e7a88be5a4a7e9a298efbc9a227d2c207b226964223a202232333338393532642d303462302d343134302d626537322d613163613939653432336330222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022434f4445222c20227469746c65223a2022e9ab98e9a291e4bba3e7a081e6a8a1e69dbf222c2022626f6479223a20226060606a6176615c6e2f2f20e5b8b8e88083e4bba3e7a081e6a8a1e69dbf5c6e6060605c6e5c6e2d20e6a8a1e69dbfe8afb4e6988eefbc9a227d2c207b226964223a202232353533633830362d633938352d346361392d623536612d346134653032653838316564222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e79c9fe9a298e7b2bee7bb83222c2022626f6479223a20222d20e79c9fe9a29831efbc9ae88083e782b9202f20e6809de8b7af5c6e2d20e79c9fe9a29832efbc9ae88083e782b9202f20e6809de8b7af227d2c207b226964223a202237383661373932382d653964372d343639332d386339612d336161653461643630613830222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e99499e9a298e6b885e99bb6222c2022626f6479223a20222d20e4b8aae4babae99499e9a298e59b9ee9a1beefbc9a5c6e2d20e69893e99499e782b9e6b885e58d95efbc9a227d2c207b226964223a202231353666386562302d613963322d343964372d613366622d613730636233343131623838222c20227a6f6e65223a2022434f4e54454e54222c20226b696e64223a2022444546494e4954494f4e222c20227469746c65223a2022e88083e5898de58faee598b1222c2022626f6479223a20222d20e697b6e997b4e58886e9858defbc9a5c6e2d20e6a380e69fa5e6b885e58d95efbc9a227d5d7d' USING utf8mb4) AS JSON) WHERE `id` = 10 AND `is_system` = 1;

-- ============================================================
-- 2026-12 学情数据中台（javascene_data）最终表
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
-- 2026-12 最终表补齐：monitor / knowledge verify 审计 / 审计列
-- 说明：本段追加在 init 末尾；CREATE/ALTER 均做存在性判断，可重复执行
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
-- 审计列最终补齐：所有继承 BaseEntity 的业务表
-- ------------------------------------------------------------
DROP PROCEDURE IF EXISTS `add_col_if_missing`;
DELIMITER $$
CREATE PROCEDURE `add_col_if_missing`(
    IN p_schema VARCHAR(64),
    IN p_table VARCHAR(64),
    IN p_col VARCHAR(64),
    IN p_def VARCHAR(500)
)
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = p_schema AND table_name = p_table AND column_name = p_col
    ) THEN
        SET @ddl = CONCAT('ALTER TABLE `', p_schema, '`.`', p_table, '` ADD COLUMN `', p_col, '` ', p_def);
        PREPARE stmt FROM @ddl;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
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

DROP PROCEDURE IF EXISTS `add_audit_columns`;
DROP PROCEDURE IF EXISTS `add_col_if_missing`;
