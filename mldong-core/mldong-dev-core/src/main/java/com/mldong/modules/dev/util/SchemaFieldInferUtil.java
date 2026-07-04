package com.mldong.modules.dev.util;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.mldong.modules.dev.entity.SchemaField;
import com.mldong.modules.dev.enums.SchemaFieldDataTypeEnum;

import java.util.HashMap;
import java.util.Map;

/**
 * 字段配置智能推断工具类
 * 根据字段特征(数据类型、字段名、长度等)自动推断表单组件和扩展配置
 * 
 * @author mldong
 * @since 2026-05-15
 */
public class SchemaFieldInferUtil {
    
    /**
     * 智能推断字段配置
     * @param schemaField 字段对象
     * @param tableName 表名 (用于生成字典 code)
     * @return 是否进行了推断配置
     */
    public static boolean inferFieldConfig(SchemaField schemaField, String tableName) {
        String dataTypeCode = schemaField.getDataType();
        String fieldName = schemaField.getFieldName();
        Integer fieldSize = schemaField.getFieldSize();
        
        // 转换为枚举
        SchemaFieldDataTypeEnum dataTypeEnum = null;
        try {
            if (dataTypeCode != null) {
                dataTypeEnum = SchemaFieldDataTypeEnum.forValue(Integer.valueOf(dataTypeCode));
            }
        } catch (Exception e) {
            // 忽略转换异常
        }
        
        boolean inferred = false;
        
        // 1. 主键字段或id字段自动隐藏
        // 注意:不设 addHide/editHide=1,这样生成的 form schema 会保留该字段,
        // 由前端代码生成器 (schemas.art) 通过 dependencies.show=false 隐藏。
        // 若设 addHide/editHide=1,外层 filter 会把 id 字段过滤掉,
        // 导致 devSchemaUpdate 时 param.id=null,后端 @NotNull 校验报"主键不能为空",
        // 进而产生"前端的代码生成器永远也生成不了id,编辑就会报错"。
        if ("id".equalsIgnoreCase(fieldName) || (schemaField.getIsPrimary() != null && schemaField.getIsPrimary() == 1)) {
            setComponentAndExt(schemaField, "Input", buildExt()
                .set("listHide", 1)
                .set("viewHide", 1)
                .set("Input_type", "hidden")
            );
            return true;
        }
        
        // 2. 根据数据类型枚举 + 字段名推断组件
        String component = inferComponent(dataTypeEnum, fieldName, fieldSize);
        
        if (component != null) {
            JSONObject ext = inferExt(dataTypeEnum, fieldName, fieldSize, component, tableName);
            setComponentAndExt(schemaField, component, ext);
            inferred = true;
        }
        
        return inferred;
    }
    
    /**
     * 推断表单组件类型
     */
    private static String inferComponent(SchemaFieldDataTypeEnum dataTypeEnum, 
                                        String fieldName, Integer fieldSize) {
        if (dataTypeEnum == null) {
            return null;
        }
        
        // 文本类
        if (dataTypeEnum == SchemaFieldDataTypeEnum.STRING) {
            if (fieldSize != null && fieldSize > 200) {
                return "Textarea";
            }
            return "Input";
        }
        
        // 长文本
        if (dataTypeEnum == SchemaFieldDataTypeEnum.CLOB) {
            return "Textarea";
        }
        
        // 数字类
        if (dataTypeEnum == SchemaFieldDataTypeEnum.INTEGER || 
            dataTypeEnum == SchemaFieldDataTypeEnum.LONG ||
            dataTypeEnum == SchemaFieldDataTypeEnum.SHORT ||
            dataTypeEnum == SchemaFieldDataTypeEnum.BYTE ||
            dataTypeEnum == SchemaFieldDataTypeEnum.BIG_INTEGER) {
            
            // 优先判断特殊字段 (TableLink 等)
            if (fieldName != null && fieldName.contains("process_instance")) {
                return "TableLink";
            }
            
            // ID 关联字段
            if (fieldName != null && fieldName.endsWith("_id")) {
                // 特殊处理: dept_id -> ApiTreeSelect
                if (fieldName.contains("dept")) {
                    return "ApiTreeSelect";
                }
                return "ApiSelect";
            }
            
            // 状态/类型字段 (可能是字典)
            if (fieldName != null && (fieldName.contains("status") || 
                fieldName.contains("type") || fieldName.contains("flag"))) {
                return "ApiDict";
            }
            
            // 普通数字
            return "InputNumber";
        }
        
        // 小数类
        if (dataTypeEnum == SchemaFieldDataTypeEnum.BIG_DECIMAL || 
            dataTypeEnum == SchemaFieldDataTypeEnum.FLOAT || 
            dataTypeEnum == SchemaFieldDataTypeEnum.DOUBLE) {
            return "InputNumber";
        }
        
        // 布尔类型 -> ApiDict (yes_no)
        if (dataTypeEnum == SchemaFieldDataTypeEnum.BOOLEAN) {
            return "ApiDict";
        }
        
        // 日期时间类
        if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE || 
            dataTypeEnum == SchemaFieldDataTypeEnum.DATE_SQL ||
            dataTypeEnum == SchemaFieldDataTypeEnum.DATE) {
            return "DatePicker";
        }
        
        if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE_TIME || 
            dataTypeEnum == SchemaFieldDataTypeEnum.TIMESTAMP) {
            return "DatePicker";
        }
        
        // 特殊字段名推断
        if (fieldName != null) {
            // 图片/图标字段
            if (fieldName.contains("image") || fieldName.contains("icon") || 
                fieldName.contains("avatar") || fieldName.contains("logo")) {
                return "Upload";
            }
            
            // 文件/附件字段
            if (fieldName.contains("file") || fieldName.contains("attachment") || 
                fieldName.contains("document")) {
                return "Upload";
            }
        }
        
        // 默认输入框
        return "Input";
    }
    
    /**
     * 推断扩展配置
     */
    private static JSONObject inferExt(SchemaFieldDataTypeEnum dataTypeEnum, 
                                       String fieldName, Integer fieldSize, 
                                       String component, String tableName) {
        JSONObject ext = buildExt();
        
        // 通用配置: 必填推断
        if (nullableToRequired(fieldName)) {
            ext.set("required", 1);
        }
        
        // 根据组件类型配置
        switch (component) {
            case "ApiSelect":
                // 推断关联 API
                String relationTable = extractRelationTable(fieldName);
                if (StrUtil.isNotEmpty(relationTable)) {
                    ext.set("ApiSelect_api", "/" + relationTable + "/select");
                    ext.set("ApiSelect_immediate", true);
                    // 关联表配置 (storageType=4 ONE2ONE)
                    // targetTable 会在导入后由前端/后端填充 schema ID
                    // foreignKey 是子表中的外键字段 (这里就是当前字段)
                }
                break;
                
            case "ApiTreeSelect":
                // 树形选择 (如部门)
                if (fieldName != null && fieldName.contains("dept")) {
                    ext.set("ApiTreeSelect_api", "/sys/dept/tree");
                    ext.set("ApiTreeSelect_immediate", true);
                    // 关联表配置 (storageType=4 ONE2ONE)
                }
                break;
                
            case "ApiDict":
                // 布尔类型使用 yes_no 字典
                if (dataTypeEnum == SchemaFieldDataTypeEnum.BOOLEAN) {
                    ext.set("ApiDict_code", "yes_no");
                    ext.set("ApiDict_renderType", "RadioGroup");
                    ext.set("ApiDict_isBtn", true);
                } else {
                    // 其他字典 (带表名前缀)
                    String dictCode = extractDictCode(fieldName, tableName);
                    if (StrUtil.isNotEmpty(dictCode)) {
                        ext.set("ApiDict_code", dictCode);
                        ext.set("ApiDict_renderType", "Select");
                    }
                }
                break;
                
            case "TableLink":
                // 流程实例链接 - 仅列表和详情可见
                ext.set("addHide", 1);
                ext.set("editHide", 1);
                break;
                
            case "DatePicker":
                // 日期格式配置
                if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE) {
                    ext.set("DatePicker_valueFormat", "YYYY-MM-DD");
                    ext.set("DatePicker_format", "YYYY-MM-DD");
                } else if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE_TIME || 
                           dataTypeEnum == SchemaFieldDataTypeEnum.TIMESTAMP) {
                    ext.set("DatePicker_valueFormat", "YYYY-MM-DD HH:mm:ss");
                    ext.set("DatePicker_format", "YYYY-MM-DD HH:mm:ss");
                }
                break;
                
            case "Upload":
                // 文件上传配置
                if (fieldName != null && (fieldName.contains("image") || 
                    fieldName.contains("icon") || fieldName.contains("avatar"))) {
                    ext.set("Upload_maxSize", 2);
                    ext.set("Upload_multiple", false);
                    ext.set("Upload_listType", "picture-card");
                } else {
                    ext.set("Upload_maxSize", 10);
                    ext.set("Upload_multiple", true);
                    ext.set("Upload_listType", "text");
                }
                break;
                
            case "InputNumber":
                // 数字输入配置
                ext.set("min", 0);
                break;
        }
        
        // 搜索字段推断
        String searchType = inferSearchType(fieldName, component, dataTypeEnum);
        if (searchType != null) {
            ext.set("search", 1);
            ext.set("searchType", searchType);
        }
        
        return ext;
    }
    
    /**
     * 设置组件和扩展配置
     */
    private static void setComponentAndExt(SchemaField schemaField, 
                                          String component, JSONObject ext) {
        schemaField.setComponent(component);
        if (ext != null && !ext.isEmpty()) {
            schemaField.setVariable(JSONUtil.toJsonStr(ext));
        }
    }
    
    /**
     * 构建扩展配置对象
     */
    private static JSONObject buildExt() {
        JSONObject ext = JSONUtil.createObj();
        // 默认配置
        ext.set("addHide", 0);
        ext.set("editHide", 0);
        ext.set("listHide", 0);
        ext.set("viewHide", 0);
        ext.set("required", 0);
        ext.set("search", 0);
        return ext;
    }
    
    /**
     * 设置默认排序
     */
    private static boolean setDefaultSort(SchemaField schemaField) {
        String fieldName = schemaField.getFieldName();
        
        // 常用字段默认显示在列表
        if (fieldName != null && !fieldName.startsWith("create_") && 
            !fieldName.startsWith("update_") && !fieldName.equals("is_deleted")) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 推断是否必填
     */
    private static boolean nullableToRequired(String fieldName) {
        if (fieldName == null) return false;
        
        // 名称类字段通常必填
        if (fieldName.contains("name") || fieldName.contains("title") || 
            fieldName.contains("code")) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 推断搜索类型
     */
    private static String inferSearchType(String fieldName, String component, 
                                          SchemaFieldDataTypeEnum dataTypeEnum) {
        if (fieldName == null) return null;
        
        // 状态、类型字段 -> IN
        if (fieldName.contains("status") || fieldName.contains("type")) {
            return "IN";
        }
        
        // ID 关联字段 -> IN
        if ("ApiSelect".equals(component) || "ApiTreeSelect".equals(component)) {
            return "IN";
        }
        
        // 字典字段 -> IN
        if ("ApiDict".equals(component)) {
            return "IN";
        }
        
        // 短文本字段 -> LIKE
        if ("Input".equals(component) && dataTypeEnum == SchemaFieldDataTypeEnum.STRING) {
            return "LIKE";
        }
        
        // 数字类型 -> EQ
        if ("InputNumber".equals(component)) {
            return "EQ";
        }
        
        // 日期类型 -> EQ
        if ("DatePicker".equals(component)) {
            return "EQ";
        }
        
        return null;
    }
    
    /**
     * 从字段名提取关联表名
     * 例如: user_id -> user, dept_id -> dept
     */
    private static String extractRelationTable(String fieldName) {
        if (fieldName == null || !fieldName.endsWith("_id")) {
            return null;
        }
        
        // 去掉 _id 后缀
        String tableName = fieldName.substring(0, fieldName.length() - 3);
        
        // 常见关联表映射
        Map<String, String> tableMapping = new HashMap<>();
        tableMapping.put("user", "sys/user");
        tableMapping.put("dept", "sys/dept");
        tableMapping.put("role", "sys/role");
        tableMapping.put("dict", "sys/dict");
        tableMapping.put("file", "sys/file");
        
        return tableMapping.getOrDefault(tableName, tableName);
    }
    
    /**
     * 从字段名提取字典 code
     * 例如: reason_type + biz_leave -> biz_leave_reason_type
     */
    private static String extractDictCode(String fieldName, String tableName) {
        if (fieldName == null) {
            return null;
        }
        
        // 包含 status/type/flag 的字段可能是字典
        if (fieldName.endsWith("_type") || fieldName.endsWith("_status") || 
            fieldName.endsWith("_flag")) {
            // 生成字典 code: {tableName}_{fieldName}
            // 例如: biz_leave + reason_type -> biz_leave_reason_type
            if (StrUtil.isNotEmpty(tableName)) {
                return tableName + "_" + fieldName;
            }
            return fieldName;
        }
        
        return null;
    }
}
