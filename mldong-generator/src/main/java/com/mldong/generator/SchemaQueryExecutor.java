package com.mldong.generator;

import cn.hutool.core.util.StrUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Schema 元数据查询工具 (boot3 独立实现)
 * 查询 dev_schema 和 dev_schema_field 表的所有数据,输出 JSON 格式
 * 
 * 使用方式:
 * mvn compile exec:java -Dexec.mainClass="com.mldong.generator.SchemaQueryExecutor" \
 *   -Dexec.args="-url jdbc:mysql://host:3306/db -user root -pass password"
 *
 * @author mldong
 * @date 2026-05-15
 */
public class SchemaQueryExecutor {

    public static void main(String[] args) throws Exception {
        // 解析命令行参数
        CommandLineArgs cmdArgs = parseArgs(args);
        
        if (cmdArgs == null || StrUtil.isBlank(cmdArgs.url) || StrUtil.isBlank(cmdArgs.username)) {
            System.err.println("错误: 缺少必要的数据库连接参数");
            System.err.println("使用方式: mvn exec:java -Dexec.mainClass=\"com.mldong.generator.SchemaQueryExecutor\" -Dexec.args=\"-url jdbc:mysql://host:3306/db -user username -pass password\"");
            System.exit(1);
        }

        String dbUrl = cmdArgs.url;
        String dbUsername = cmdArgs.username;
        String dbPassword = cmdArgs.password;
        String driver = StrUtil.isNotBlank(cmdArgs.driver) ? cmdArgs.driver : "com.mysql.cj.jdbc.Driver";

        System.out.println("========================================");
        System.out.println("  Schema 元数据查询工具");
        System.out.println("========================================");
        System.out.println("数据库: " + dbUrl);
        System.out.println("用户: " + dbUsername);
        System.out.println();

        // 加载驱动
        Class.forName(driver);

        // 执行查询
        try (Connection conn = DriverManager.getConnection(dbUrl, dbUsername, dbPassword)) {
            querySchemaData(conn);
        }
    }

    /**
     * 查询所有 schema 元数据
     */
    private static void querySchemaData(Connection conn) throws SQLException {
        String schemaSql = "SELECT s.id AS schema_id, s.table_name, s.remark, " +
                          "s.table_type, s.form_type, s.is_tree, s.variable " +
                          "FROM dev_schema s " +
                          "WHERE s.is_deleted = 0 " +
                          "ORDER BY s.table_name";

        String fieldSql = "SELECT sf.schema_id, sf.id AS field_id, sf.field_name, " +
                         "sf.remark, sf.data_type, sf.field_size, " +
                         "sf.is_primary, sf.nullable, sf.default_value, " +
                         "sf.component, sf.variable, sf.sort " +
                         "FROM dev_schema_field sf " +
                         "WHERE sf.is_deleted = 0 " +
                         "ORDER BY sf.schema_id, sf.sort";

        // 1. 查询所有表
        Map<String, Map<String, Object>> schemaMap = new HashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(schemaSql)) {
            
            while (rs.next()) {
                String schemaId = rs.getString("schema_id");
                Map<String, Object> schema = new HashMap<>();
                schema.put("schemaId", schemaId);
                schema.put("tableName", rs.getString("table_name"));
                schema.put("remark", rs.getString("remark"));
                schema.put("tableType", rs.getInt("table_type"));
                schema.put("formType", rs.getInt("form_type"));
                schema.put("isTree", rs.getInt("is_tree"));
                
                // 从 variable 中解析 moduleName
                String variable = rs.getString("variable");
                if (StrUtil.isNotBlank(variable)) {
                    try {
                        // 简单的字符串查找,避免依赖 JSON 库
                        int idx = variable.indexOf("\"moduleName\"");
                        if (idx != -1) {
                            int start = variable.indexOf("\"", idx + 13) + 1;
                            int end = variable.indexOf("\"", start);
                            if (start > 0 && end > start) {
                                schema.put("moduleName", variable.substring(start, end));
                            }
                        }
                    } catch (Exception e) {
                        // 忽略解析错误
                    }
                }
                
                schema.put("fields", new ArrayList<Map<String, Object>>());
                schemaMap.put(schemaId, schema);
            }
        }

        // 2. 查询所有字段
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(fieldSql)) {
            
            while (rs.next()) {
                String schemaId = rs.getString("schema_id");
                Map<String, Object> schema = schemaMap.get(schemaId);
                if (schema == null) continue;

                Map<String, Object> field = new HashMap<>();
                field.put("fieldId", rs.getString("field_id"));
                field.put("fieldName", rs.getString("field_name"));
                field.put("remark", rs.getString("remark"));
                field.put("dataType", rs.getString("data_type"));
                field.put("fieldSize", rs.getInt("field_size"));
                field.put("isPrimary", rs.getInt("is_primary"));
                field.put("nullable", rs.getInt("nullable"));
                field.put("defaultValue", rs.getString("default_value"));
                field.put("component", rs.getString("component"));
                field.put("variable", rs.getString("variable"));
                field.put("sort", rs.getString("sort"));

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> fields = (List<Map<String, Object>>) schema.get("fields");
                fields.add(field);
            }
        }

        // 3. 输出 JSON 格式
        List<Map<String, Object>> result = new ArrayList<>(schemaMap.values());
        System.out.println(toJson(result));
        
        System.out.println();
        System.out.println("========================================");
        System.out.println("  查询完成");
        System.out.println("  共查询到 " + result.size() + " 个表");
        System.out.println("========================================");
    }

    /**
     * 解析命令行参数
     */
    private static CommandLineArgs parseArgs(String[] args) {
        if (args == null || args.length == 0) {
            return null;
        }

        CommandLineArgs cmdArgs = new CommandLineArgs();
        
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            
            if (("-url".equals(arg) || "--url".equals(arg)) && i + 1 < args.length) {
                cmdArgs.url = args[++i];
            } else if (("-user".equals(arg) || "--user".equals(arg)) && i + 1 < args.length) {
                cmdArgs.username = args[++i];
            } else if (("-pass".equals(arg) || "--pass".equals(arg)) && i + 1 < args.length) {
                cmdArgs.password = args[++i];
            } else if (("-driver".equals(arg) || "--driver".equals(arg)) && i + 1 < args.length) {
                cmdArgs.driver = args[++i];
            }
        }
        
        return cmdArgs;
    }

    /**
     * 简单的 JSON 序列化工具 (避免依赖额外的 JSON 库)
     */
    private static String toJson(Object obj) {
        if (obj == null) return "null";
        if (obj instanceof String) return "\"" + escapeJson((String) obj) + "\"";
        if (obj instanceof Number) return obj.toString();
        if (obj instanceof Boolean) return obj.toString();
        
        if (obj instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) obj;
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) sb.append(",");
                sb.append("\"").append(escapeJson(String.valueOf(entry.getKey()))).append("\":");
                sb.append(toJson(entry.getValue()));
                first = false;
            }
            sb.append("}");
            return sb.toString();
        }
        
        if (obj instanceof List) {
            List<?> list = (List<?>) obj;
            StringBuilder sb = new StringBuilder();
            sb.append("[");
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(toJson(list.get(i)));
            }
            sb.append("]");
            return sb.toString();
        }
        
        return "\"" + escapeJson(String.valueOf(obj)) + "\"";
    }
    
    private static String escapeJson(String str) {
        if (str == null) return "";
        return str.replace("\\", "\\\\")
                  .replace("\"", "\\\"")
                  .replace("\n", "\\n")
                  .replace("\r", "\\r")
                  .replace("\t", "\\t");
    }

    /**
     * 命令行参数封装
     */
    static class CommandLineArgs {
        String url;
        String username;
        String password;
        String driver;
    }
}
