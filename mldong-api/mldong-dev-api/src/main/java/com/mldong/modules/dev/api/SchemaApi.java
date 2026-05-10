package com.mldong.modules.dev.api;

import cn.hutool.core.lang.Dict;

/**
 * @author mldong
 * @date 2024/3/25
 */
public interface SchemaApi {
    /**
     * 获取元数据
     * @param id
     * @return
     */
    Dict getSchema(Long id);

    /**
     * 获取元数据
     * @param tableName
     * @return
     */
    Dict getSchema(String tableName);
    /**
     * 获取元数据
     * @param tableName
     * @param hasGroup
     * @return
     */
    Dict getSchema(String tableName, boolean hasGroup);

    /**
     * 获取某张表的字段组件
     * @param tableName
     * @param fieldName
     * @return
     */
    String getSchemaFieldComponent(String tableName,String fieldName);
    /**
     * 验证表名
     * @param tableName
     * @return
     */
    boolean validateTableName(String tableName);
    /**
     * 验证表字段
     * @param tableName
     * @param fieldName
     * @return
     */
    boolean validateTableField(String tableName,String... fieldName);
    /**
     * 过滤表单数据，只保留表中存在的字段
     * 支持驼峰和下划线混合格式
     *
     * @param tableName 表名
     * @param formData 原始表单数据
     * @return 过滤后的数据（键为下划线格式）
     */
    Dict filterTableFields(String tableName, Dict formData);
}
