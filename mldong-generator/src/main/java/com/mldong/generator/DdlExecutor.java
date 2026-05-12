package com.mldong.generator;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.setting.Setting;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * DDL 执行工具类
 * 读取SQL文件并执行到指定的MySQL数据库
 *
 * 使用方式：
 * 1. 将DDL脚本放在 mldong-generator/src/main/resources/sql/ 目录下
 * 2. 在 gencode.setting 中配置数据库连接
 * 3. 执行本类的main方法：
 *    mvn exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor"
 *    或带参数：mvn exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" -Dexec.args="docs/sql/stu_tables.sql"
 *
 * @author mldong
 * @date 2026-05-12
 */
public class DdlExecutor {

    /**
     * 主函数
     * 支持两种方式：
     * 1. 无参数：使用 gencode.setting 中配置的数据库，执行 resources/sql/ 目录下所有 .sql 文件
     * 2. 带参数：执行指定的SQL文件路径（相对于项目根目录）
     */
    public static void main(String[] args) throws Exception {
        // 读取配置
        Setting setting = new Setting("gencode.setting");
        String dbUrl = setting.get("db.url");
        String dbUsername = setting.get("db.username");
        String dbPassword = setting.get("db.password");

        System.out.println("========================================");
        System.out.println("  DDL 执行工具");
        System.out.println("========================================");
        System.out.println("数据库: " + dbUrl);
        System.out.println("用户: " + dbUsername);
        System.out.println();

        // 获取项目根目录（mldong-generator的上级目录）
        String projectRootDir = setting.getStr("targetProject", System.getProperty("user.dir"));
        if ("..".equals(setting.getStr("targetProject"))) {
            projectRootDir = new File(System.getProperty("user.dir")).getParent();
        }

        List<String> sqlFiles = new ArrayList<>();

        if (args.length > 0 && StrUtil.isNotBlank(args[0])) {
            // 指定文件路径
            String sqlFile = args[0];
            File file = new File(projectRootDir, sqlFile);
            if (!file.exists()) {
                // 尝试相对于 generator 目录
                file = new File(System.getProperty("user.dir"), sqlFile);
            }
            if (file.exists()) {
                sqlFiles.add(file.getAbsolutePath());
            } else {
                System.err.println("错误: SQL文件不存在 - " + sqlFile);
                System.exit(1);
            }
        } else {
            // 默认执行 resources/sql/ 目录下的所有sql文件
            String sqlDir = System.getProperty("user.dir") + File.separator + "src" + File.separator + "main" + File.separator + "resources" + File.separator + "sql";
            File dir = new File(sqlDir);
            if (dir.exists() && dir.isDirectory()) {
                File[] files = dir.listFiles((d, name) -> name.endsWith(".sql"));
                if (files != null && files.length > 0) {
                    for (File f : files) {
                        sqlFiles.add(f.getAbsolutePath());
                    }
                }
            }

            // 也检查项目根目录下的 docs/sql/ 目录
            String docsSqlDir = projectRootDir + File.separator + "docs" + File.separator + "sql";
            File docsDir = new File(docsSqlDir);
            if (docsDir.exists() && docsDir.isDirectory()) {
                File[] files = docsDir.listFiles((d, name) -> name.endsWith(".sql"));
                if (files != null && files.length > 0) {
                    for (File f : files) {
                        if (!sqlFiles.contains(f.getAbsolutePath())) {
                            sqlFiles.add(f.getAbsolutePath());
                        }
                    }
                }
            }
        }

        if (sqlFiles.isEmpty()) {
            System.out.println("未找到要执行的SQL文件。");
            System.out.println("使用方式: mvn exec:java -Dexec.mainClass=\"com.mldong.generator.DdlExecutor\" -Dexec.args=\"path/to/file.sql\"");
            return;
        }

        // 执行每个SQL文件
        Connection conn = null;
        try {
            // 加载驱动
            Class.forName("com.mysql.cj.jdbc.Driver");
            conn = DriverManager.getConnection(dbUrl, dbUsername, dbPassword);
            conn.setAutoCommit(false);

            for (String sqlFile : sqlFiles) {
                System.out.println("----------------------------------------");
                System.out.println("执行文件: " + sqlFile);
                System.out.println("----------------------------------------");
                executeSqlFile(conn, sqlFile);
                conn.commit();
                System.out.println("✅ 文件执行成功！");
                System.out.println();
            }

            System.out.println("========================================");
            System.out.println("  全部DDL执行完成！");
            System.out.println("========================================");

        } catch (Exception e) {
            if (conn != null) {
                try {
                    conn.rollback();
                    System.err.println("事务已回滚。");
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
            System.err.println("❌ DDL执行失败: " + e.getMessage());
            e.printStackTrace();
        } finally {
            if (conn != null) {
                try {
                    conn.setAutoCommit(true);
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * 执行单个SQL文件
     */
    private static void executeSqlFile(Connection conn, String filePath) throws Exception {
        String content = FileUtil.readUtf8String(new File(filePath));
        if (StrUtil.isBlank(content)) {
            System.out.println("  文件为空，跳过。");
            return;
        }

        // 分割SQL语句（按分号分割）
        List<String> statements = splitSqlStatements(content);
        int successCount = 0;
        int skipCount = 0;
        int failCount = 0;

        try (Statement stmt = conn.createStatement()) {
            for (String sql : statements) {
                String trimmedSql = sql.trim();
                if (StrUtil.isBlank(trimmedSql) || trimmedSql.startsWith("--")) {
                    continue;
                }

                try {
                    boolean isResult = stmt.execute(trimmedSql);
                    successCount++;
                    System.out.println("  ✓ 执行成功: " + truncateSql(trimmedSql));
                } catch (SQLException e) {
                    // 如果表已存在或其他可忽略的错误，跳过
                    String errorMsg = e.getMessage().toLowerCase();
                    if (errorMsg.contains("already exists") || errorMsg.contains("table exists")) {
                        skipCount++;
                        System.out.println("  ⊘ 已存在，跳过: " + truncateSql(trimmedSql));
                    } else {
                        failCount++;
                        System.err.println("  ✗ 执行失败: " + truncateSql(trimmedSql));
                        System.err.println("    错误: " + e.getMessage());
                        throw e;
                    }
                }
            }
        }

        System.out.println("  统计: 成功 " + successCount + " 条, 跳过 " + skipCount + " 条, 失败 " + failCount + " 条");
    }

    /**
     * 分割SQL语句，处理注释和空行
     */
    private static List<String> splitSqlStatements(String sqlContent) {
        List<String> statements = new ArrayList<>();
        StringBuilder currentStatement = new StringBuilder();
        String[] lines = sqlContent.split("\\r?\\n");

        for (String line : lines) {
            String trimmedLine = line.trim();

            // 跳过纯注释行
            if (trimmedLine.startsWith("--") || trimmedLine.startsWith("#")) {
                continue;
            }

            // 跳过空行
            if (trimmedLine.isEmpty()) {
                continue;
            }

            // 去掉行内注释
            if (trimmedLine.contains("--")) {
                trimmedLine = trimmedLine.substring(0, trimmedLine.indexOf("--")).trim();
            }

            currentStatement.append(trimmedLine).append(" ");

            // 如果行以分号结尾，说明是一条完整的语句
            if (trimmedLine.endsWith(";")) {
                String stmt = currentStatement.toString().trim();
                if (stmt.endsWith(";")) {
                    stmt = stmt.substring(0, stmt.length() - 1);
                }
                if (StrUtil.isNotBlank(stmt)) {
                    statements.add(stmt);
                }
                currentStatement = new StringBuilder();
            }
        }

        // 处理最后一条没有分号的语句
        String remaining = currentStatement.toString().trim();
        if (StrUtil.isNotBlank(remaining)) {
            if (remaining.endsWith(";")) {
                remaining = remaining.substring(0, remaining.length() - 1);
            }
            statements.add(remaining);
        }

        return statements;
    }

    /**
     * 截断SQL语句用于显示
     */
    private static String truncateSql(String sql) {
        if (sql.length() <= 80) {
            return sql;
        }
        return sql.substring(0, 80) + "...";
    }
}
