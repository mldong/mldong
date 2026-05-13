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
 * 支持两种使用方式：
 * 1. 无参数模式（默认）：读取 gencode.setting 配置文件（适合 IDE 右键运行）
 * 2. 命令行参数模式：通过命令行参数传入配置（适合 AI 自动化调用）
 *
 * 命令行参数使用方式：
 * mvn exec:java -Dexec.mainClass="com.mldong.generator.DdlExecutor" -Dexec.args="-url jdbc:mysql://host:3306/db -user root -pass password -file path/to/file.sql"
 *
 * 参数说明：
 *   -url, --url      数据库连接URL（必填）
 *   -user, --user    数据库用户名（必填）
 *   -pass, --pass    数据库密码（必填）
 *   -driver, --driver JDBC驱动类名（可选，默认 com.mysql.cj.jdbc.Driver）
 *   -file, --file    SQL文件路径，支持多个文件用逗号分隔（可选，默认执行项目 docs/sql/ 目录下所有.sql）
 *
 * @author mldong
 * @date 2026-05-12
 */
public class DdlExecutor {

    /**
     * 主函数
     * 支持两种方式：
     * 1. 无参数：使用 gencode.setting 中配置的数据库，执行 docs/sql/ 目录下所有 .sql 文件
     * 2. 带参数：使用命令行参数指定的数据库和SQL文件
     */
    public static void main(String[] args) throws Exception {
        String dbUrl, dbUsername, dbPassword, driver;
        String sqlFileParam = null;

        // 判断是否使用命令行参数模式
        if (args != null && args.length > 0) {
            // 命令行参数模式
            CommandLineArgs cmdArgs = parseArgs(args);

            if (cmdArgs == null || StrUtil.isBlank(cmdArgs.url) || StrUtil.isBlank(cmdArgs.username)) {
                System.err.println("错误: 缺少必要的数据库连接参数");
                System.err.println("使用方式: mvn exec:java -Dexec.mainClass=\"com.mldong.generator.DdlExecutor\" -Dexec.args=\"-url jdbc:mysql://host:3306/db -user username -pass password -file path/to/file.sql\"");
                System.exit(1);
            }

            dbUrl = cmdArgs.url;
            dbUsername = cmdArgs.username;
            dbPassword = cmdArgs.password;
            driver = cmdArgs.driver;
            sqlFileParam = cmdArgs.sqlFile;

            System.out.println("========================================");
            System.out.println("  DDL 执行工具 - 命令行参数模式");
            System.out.println("========================================");
            System.out.println("数据库: " + dbUrl);
            System.out.println("用户: " + dbUsername);
            System.out.println();
        } else {
            // 配置文件模式（默认）
            Setting setting = new Setting("gencode.setting");
            dbUrl = setting.get("db.url");
            dbUsername = setting.get("db.username");
            dbPassword = setting.get("db.password");
            driver = "com.mysql.cj.jdbc.Driver"; // 配置文件模式默认驱动

            System.out.println("========================================");
            System.out.println("  DDL 执行工具 - 配置文件模式");
            System.out.println("========================================");
            System.out.println("数据库: " + dbUrl);
            System.out.println("用户: " + dbUsername);
            System.out.println();
        }

        // 获取SQL文件列表
        List<String> sqlFiles = getSqlFiles(sqlFileParam);

        if (sqlFiles.isEmpty()) {
            System.out.println("未找到要执行的SQL文件。");
            System.out.println("使用方式: mvn exec:java -Dexec.mainClass=\"com.mldong.generator.DdlExecutor\" -Dexec.args=\"-url jdbc:mysql://host:3306/db -user username -pass password -file path/to/file.sql\"");
            return;
        }

        // 执行每个SQL文件
        Connection conn = null;
        try {
            // 加载驱动
            Class.forName(driver);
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
     * 解析命令行参数
     */
    private static CommandLineArgs parseArgs(String[] args) {
        CommandLineArgs cmdArgs = new CommandLineArgs();
        cmdArgs.driver = "com.mysql.cj.jdbc.Driver"; // 默认驱动

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-url":
                case "--url":
                    if (i + 1 < args.length) {
                        cmdArgs.url = args[++i];
                    }
                    break;
                case "-user":
                case "--user":
                    if (i + 1 < args.length) {
                        cmdArgs.username = args[++i];
                    }
                    break;
                case "-pass":
                case "--pass":
                    if (i + 1 < args.length) {
                        cmdArgs.password = args[++i];
                    }
                    break;
                case "-driver":
                case "--driver":
                    if (i + 1 < args.length) {
                        cmdArgs.driver = args[++i];
                    }
                    break;
                case "-file":
                case "--file":
                    if (i + 1 < args.length) {
                        cmdArgs.sqlFile = args[++i];
                    }
                    break;
            }
        }

        return cmdArgs;
    }

    /**
     * 获取SQL文件列表
     */
    private static List<String> getSqlFiles(String sqlFileParam) {
        List<String> sqlFiles = new ArrayList<>();

        // 获取项目根目录（mldong-generator的上级目录）
        String projectRootDir = new File(System.getProperty("user.dir")).getParent();

        if (StrUtil.isNotBlank(sqlFileParam)) {
            // 指定文件路径（支持逗号分隔多个文件）
            String[] files = sqlFileParam.split(",");
            for (String file : files) {
                file = file.trim();
                File f = new File(projectRootDir, file);
                if (!f.exists()) {
                    // 尝试相对于 generator 目录
                    f = new File(System.getProperty("user.dir"), file);
                }
                if (f.exists()) {
                    sqlFiles.add(f.getAbsolutePath());
                } else {
                    System.err.println("警告: SQL文件不存在 - " + file);
                }
            }
        } else {
            // 默认执行项目根目录下的 docs/sql/ 目录
            String docsSqlDir = projectRootDir + File.separator + "docs" + File.separator + "sql";
            File docsDir = new File(docsSqlDir);
            if (docsDir.exists() && docsDir.isDirectory()) {
                File[] files = docsDir.listFiles((d, name) -> name.endsWith(".sql"));
                if (files != null && files.length > 0) {
                    for (File f : files) {
                        sqlFiles.add(f.getAbsolutePath());
                    }
                }
            }
        }

        return sqlFiles;
    }

    /**
     * 命令行参数类
     */
    private static class CommandLineArgs {
        String url;
        String username;
        String password;
        String driver;
        String sqlFile;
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
