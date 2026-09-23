-- =====================================================================
-- add_i18n_variable.sql · i18n 方案 B：六表补 variable 扩展属性列（P0+P2，已拍板全量）
-- 目标表：sys_dict / sys_dict_item / dev_schema_group / sys_dept / sys_post / sys_role
--   i18n 数据挂在 variable.i18n = {"zh-CN":"..","en-US":".."}，主列语义不变
-- 幂等：目标表不存在或列已存在一律跳过，可安全重复执行（MySQL 5.7 / 8.0 兼容）
-- 用法：mysql --default-character-set=utf8mb4 -h <host> -u<user> -p <库名> < add_i18n_variable.sql
-- 备注：sys_menu / sys_notice / sys_message 自带 variable 列，不在本脚本内；
--       远古代库（sys_dept / sys_post 无 remark 列者，如线上与 160 的 mldong 库）
--       改用 add_i18n_variable_mldong_patch.sql（无 AFTER 变体）
-- 编码：本文件 UTF-8，务必带 --default-character-set=utf8mb4（防列注释乱码）
-- =====================================================================

-- [P0] sys_dict.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dict')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dict' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: sys_dict.variable（表不存在或列已存在）''',
  'ALTER TABLE `sys_dict` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [P0] sys_dict_item.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dict_item')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dict_item' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: sys_dict_item.variable（表不存在或列已存在）''',
  'ALTER TABLE `sys_dict_item` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [P0] dev_schema_group.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dev_schema_group')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dev_schema_group' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: dev_schema_group.variable（表不存在或列已存在）''',
  'ALTER TABLE `dev_schema_group` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [P2] sys_dept.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dept')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_dept' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: sys_dept.variable（表不存在或列已存在）''',
  'ALTER TABLE `sys_dept` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [P2] sys_post.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_post')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_post' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: sys_post.variable（表不存在或列已存在）''',
  'ALTER TABLE `sys_post` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- [P2] sys_role.variable
SET @s = (SELECT IF(
  NOT EXISTS(SELECT 1 FROM information_schema.TABLES
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_role')
  OR EXISTS(SELECT 1 FROM information_schema.COLUMNS
            WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_role' AND COLUMN_NAME = 'variable'),
  'SELECT ''skip: sys_role.variable（表不存在或列已存在）''',
  'ALTER TABLE `sys_role` ADD COLUMN `variable` text CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci NULL COMMENT ''扩展属性JSON'' AFTER `remark`'));
PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 执行后自证：当前库六表 variable 列到位情况
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND COLUMN_NAME = 'variable'
  AND TABLE_NAME IN ('sys_dict','sys_dict_item','dev_schema_group','sys_dept','sys_post','sys_role')
ORDER BY TABLE_NAME;
