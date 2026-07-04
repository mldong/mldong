package com.mldong.modules.dev.util;

import cn.hutool.core.util.StrUtil;
import com.mldong.modules.dev.entity.SchemaField;
import com.mldong.modules.dev.enums.SchemaFieldDataTypeEnum;
import com.mldong.util.JsonTool;
import org.dromara.hutool.core.map.Dict;

import java.util.HashMap;
import java.util.Map;

/**
 * 字段配置智能推断工具类 (boot3 独立实现)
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
        // 注意(boot3):
        //  (a) 不设 addHide/editHide=1 —— 否则前端 schemas.art 外层
        //      each.filter(editHide!=1 || addHide!=1) 会把 id 字段过滤掉,
        //      form schema 不含 id → devSchemaUpdate 时 param.id=null
        //      → 后端 @NotNull 校验失败报"主键不能为空"。
        //  (b) 必须设 Input_type='hidden' —— 否则 art 模板的
        //      if (component=='Input' && componentProps.type=='hidden')
        //      不命中,id 字段以可见 Input 框出现在表单里。
        //      boot3 初次实现遗漏了 Input_type='hidden'(master 有),
        //      此处补上,与前端代码生成器对齐。
        if ("id".equalsIgnoreCase(fieldName) ||
            (schemaField.getIsPrimary() != null && schemaField.getIsPrimary() == 1)) {
            setComponentAndExt(schemaField, "Input", buildExt()
                .set("listHide", 1)
                .set("viewHide", 1)
                .set("Input_type", "hidden")
                .build());
            return true;
        }

        // 2. 推断组件类型
        String component = inferComponent(fieldName, dataTypeEnum, fieldSize);
        if (component != null) {
            inferred = true;
            
            // 3. 推断扩展配置
            Map<String, Object> ext = inferExt(fieldName, component, dataTypeEnum, tableName);
            
            // 4. 推断搜索配置
            String searchType = inferSearchType(fieldName, component, dataTypeEnum);
            if (searchType != null) {
                ext.put("search", 1);
                ext.put("searchType", searchType);
            }
            
            setComponentAndExt(schemaField, component, ext);
        }

        return inferred;
    }

    /**
     * 根据字段特征推断组件类型
     */
    private static String inferComponent(String fieldName, 
                                        SchemaFieldDataTypeEnum dataTypeEnum,
                                        Integer fieldSize) {
        if (dataTypeEnum == null) {
            return null;
        }

        // 特殊字段优先判断
        if (fieldName != null) {
            // 流程实例链接
            if (fieldName.contains("process_instance")) {
                return "TableLink";
            }
            
            // 图片字段
            if (fieldName.contains("image") || fieldName.contains("photo")) {
                return "Upload";
            }
            
            // 文件附件
            if (fieldName.contains("file") || fieldName.contains("attachment")) {
                return "Upload";
            }
            
            // 金额字段
            if (fieldName.contains("amount") || fieldName.contains("price") || 
                fieldName.contains("money") || fieldName.contains("fee")) {
                return "InputNumber";
            }
            
            // 百分比
            if (fieldName.contains("percent") || fieldName.contains("rate")) {
                return "InputNumber";
            }
            
            // 排序字段
            if (fieldName.contains("sort") || fieldName.contains("order")) {
                return "InputNumber";
            }
            
            // 数量字段
            if (fieldName.contains("count") || fieldName.contains("number") || 
                fieldName.contains("qty")) {
                return "InputNumber";
            }
            
            // 邮箱字段
            if (fieldName.contains("email")) {
                return "Input";
            }
            
            // 手机号字段
            if (fieldName.contains("mobile") || fieldName.contains("phone")) {
                return "Input";
            }
            
            // URL字段
            if (fieldName.contains("url") || fieldName.contains("link")) {
                return "Input";
            }
            
            // 状态、类型字段 -> ApiDict
            if (fieldName.contains("status") || fieldName.contains("type") || 
                fieldName.contains("flag")) {
                return "ApiDict";
            }
            
            // 备注、说明、描述 -> TextArea
            if (fieldName.contains("remark") || fieldName.contains("note") || 
                fieldName.contains("description") || fieldName.contains("content")) {
                return "TextArea";
            }
        }

        // 根据数据类型推断
        if (dataTypeEnum == SchemaFieldDataTypeEnum.STRING || 
            dataTypeEnum == SchemaFieldDataTypeEnum.CHARACTER) {
            if (fieldSize != null && fieldSize > 500) {
                return "TextArea";
            }
            return "Input";
        }
        
        // 整数类型 (包括 TINYINT)
        if (dataTypeEnum == SchemaFieldDataTypeEnum.INTEGER ||
            dataTypeEnum == SchemaFieldDataTypeEnum.LONG ||
            dataTypeEnum == SchemaFieldDataTypeEnum.SHORT ||
            dataTypeEnum == SchemaFieldDataTypeEnum.BYTE ||
            dataTypeEnum == SchemaFieldDataTypeEnum.BIG_INTEGER) {
            // ID 关联字段
            if (fieldName != null && fieldName.endsWith("_id")) {
                return "ApiSelect";
            }
            return "InputNumber";
        }
        
        // 浮点数
        if (dataTypeEnum == SchemaFieldDataTypeEnum.BIG_DECIMAL ||
            dataTypeEnum == SchemaFieldDataTypeEnum.DOUBLE ||
            dataTypeEnum == SchemaFieldDataTypeEnum.FLOAT) {
            return "InputNumber";
        }
        
        // 布尔类型
        if (dataTypeEnum == SchemaFieldDataTypeEnum.BOOLEAN) {
            return "ApiDict";
        }
        
        // 日期类型
        if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE ||
            dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE_TIME ||
            dataTypeEnum == SchemaFieldDataTypeEnum.TIMESTAMP ||
            dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_TIME) {
            return "DatePicker";
        }
        
        return "Input";
    }

    /**
     * 推断扩展配置
     */
    private static Map<String, Object> inferExt(String fieldName,
                                               String component,
                                               SchemaFieldDataTypeEnum dataTypeEnum,
                                               String tableName) {
        Map<String, Object> ext = new HashMap<>();

        switch (component) {
            case "Input":
                // 邮箱、手机号、URL 添加验证
                if (fieldName != null && fieldName.contains("email")) {
                    ext.put("Input_rule", "email");
                } else if (fieldName != null && (fieldName.contains("mobile") || fieldName.contains("phone"))) {
                    ext.put("Input_rule", "phone");
                } else if (fieldName != null && (fieldName.contains("url") || fieldName.contains("link"))) {
                    ext.put("Input_rule", "url");
                }
                break;
                
            case "InputNumber":
                // 金额字段配置精度
                if (fieldName != null && (fieldName.contains("amount") || fieldName.contains("price") || 
                    fieldName.contains("money") || fieldName.contains("fee"))) {
                    ext.put("InputNumber_precision", 2);
                }
                // 百分比配置范围
                if (fieldName != null && (fieldName.contains("percent") || fieldName.contains("rate"))) {
                    ext.put("InputNumber_min", 0);
                    ext.put("InputNumber_max", 100);
                }
                break;
                
            case "ApiDict":
                // 生成字典 code
                String dictCode = generateDictCode(fieldName, tableName);
                ext.put("ApiDict_code", dictCode);
                
                // 布尔类型使用 RadioGroup 按钮样式
                if (dataTypeEnum == SchemaFieldDataTypeEnum.BOOLEAN) {
                    ext.put("ApiDict_code", "yes_no");
                    ext.put("ApiDict_renderType", "RadioGroup");
                    ext.put("ApiDict_isBtn", true);
                }
                break;
                
            case "DatePicker":
                // 根据数据类型配置格式
                if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE) {
                    ext.put("DatePicker_valueFormat", "YYYY-MM-DD");
                    ext.put("DatePicker_format", "YYYY-MM-DD");
                } else if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_DATE_TIME || 
                           dataTypeEnum == SchemaFieldDataTypeEnum.TIMESTAMP) {
                    ext.put("DatePicker_valueFormat", "YYYY-MM-DD HH:mm:ss");
                    ext.put("DatePicker_format", "YYYY-MM-DD HH:mm:ss");
                } else if (dataTypeEnum == SchemaFieldDataTypeEnum.LOCAL_TIME) {
                    ext.put("DatePicker_valueFormat", "HH:mm:ss");
                    ext.put("DatePicker_format", "HH:mm:ss");
                }
                break;
                
            case "Upload":
                // 图片 vs 文件
                if (fieldName != null && (fieldName.contains("image") || fieldName.contains("photo"))) {
                    ext.put("Upload_listType", "picture-card");
                    ext.put("Upload_accept", "image/*");
                } else {
                    ext.put("Upload_listType", "text");
                }
                break;
                
            case "TableLink":
                // 流程实例链接 - 仅列表和详情可见
                ext.put("addHide", 1);
                ext.put("editHide", 1);
                break;
        }

        return ext;
    }

    /**
     * 推断搜索类型
     */
    private static String inferSearchType(String fieldName, 
                                         String component,
                                         SchemaFieldDataTypeEnum dataTypeEnum) {
        // 状态、类型字段 -> IN
        if (fieldName != null && (fieldName.contains("status") || fieldName.contains("type"))) {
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
     * 生成字典 code
     */
    private static String generateDictCode(String fieldName, String tableName) {
        // 布尔类型
        if (fieldName != null && (fieldName.contains("is_") || fieldName.startsWith("is"))) {
            return "yes_no";
        }
        
        // 状态字段
        if (fieldName != null && fieldName.contains("status")) {
            return tableName + "_status";
        }
        
        // 类型字段
        if (fieldName != null && fieldName.contains("type")) {
            return tableName + "_type";
        }
        
        // 默认使用字段名
        return fieldName;
    }

    /**
     * 设置组件和扩展配置
     */
    private static void setComponentAndExt(SchemaField schemaField, String component, Map<String, Object> ext) {
        schemaField.setComponent(component);
        
        if (ext != null && !ext.isEmpty()) {
            String variable = schemaField.getVariable();
            Dict dict;
            
            if (StrUtil.isNotBlank(variable)) {
                try {
                    dict = JsonTool.fromJson(variable, Dict.class);
                } catch (Exception e) {
                    dict = new Dict();
                }
            } else {
                dict = new Dict();
            }
            
            if (dict == null) {
                dict = new Dict();
            }
            
            // 合并新配置
            dict.putAll(ext);
            schemaField.setVariable(JsonTool.toJson(dict));
        }
    }

    /**
     * 构建扩展配置
     */
    private static ExtBuilder buildExt() {
        return new ExtBuilder();
    }

    /**
     * 扩展配置构建器
     */
    public static class ExtBuilder {
        private final Map<String, Object> ext = new HashMap<>();

        public ExtBuilder set(String key, Object value) {
            ext.put(key, value);
            return this;
        }

        public Map<String, Object> build() {
            return ext;
        }
    }
}
