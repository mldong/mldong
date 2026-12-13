package com.mldong.modules.wf.provider;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.Dict;
import cn.hutool.core.util.StrUtil;
import com.mldong.jeeflow.persist.meta.FieldMeta;
import com.mldong.jeeflow.persist.meta.IDynamicMetaProvider;
import com.mldong.jeeflow.persist.meta.StorageType;
import com.mldong.jeeflow.persist.meta.TableMeta;
import com.mldong.modules.dev.api.SchemaApi;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * jeeflow-persist 元数据 SPI 实现（issues/23）——把 mldong dev_schema 映射为
 * {@link TableMeta}（storageType 1-5 语义），写（MetaTableWriter）读（MetaTableReader）共用。
 *
 * <p>映射规则（对齐 LowCodeServiceUtil.tableInsert）：</p>
 * <ul>
 *   <li>NORMAL 直写：字段名 = fieldCamelName，列名缺省（自动驼峰转下划线）</li>
 *   <li>EXPAND：ext.expandFields 子字段名列表 → 列名映射（转下划线）</li>
 *   <li>ONE2ONE/ONE2MANY：ext.targetTable 为 schemaId → 解析真实表名；
 *       ext.foreignKey 为字段 id → 解析为列名（fieldCamelName 转下划线）</li>
 * </ul>
 *
 * <p>不做进程缓存：dev_schema 是设计期元数据，实时解析保证设计变更即时生效
 * （与 writer 的列探测缓存无关，低代码平台查询开销可接受）。</p>
 *
 * @author mldong
 */
@Slf4j
public class MldongMetaProvider implements IDynamicMetaProvider {

    private final SchemaApi schemaApi;

    public MldongMetaProvider(SchemaApi schemaApi) {
        this.schemaApi = schemaApi;
    }

    @Override
    public TableMeta loadTableMeta(String tableName) {
        if (tableName == null) {
            return null;
        }
        Dict schema = schemaApi.getSchema(tableName, false);
        List<Dict> columns = schema == null ? null : (List<Dict>) schema.get("columns");
        if (columns == null || columns.isEmpty()) {
            return null;   // 未定义：调用方回落表结构探测
        }
        TableMeta meta = new TableMeta();
        meta.setTableName(tableName);
        List<FieldMeta> fields = new ArrayList<>();
        for (Dict column : columns) {
            String fieldName = column.getStr("fieldCamelName");
            if (StrUtil.isEmpty(fieldName)) {
                continue;
            }
            Dict ext = (Dict) column.get("ext");
            if (ext == null) {
                ext = Dict.create();
            }
            int storageType = Convert.toInt(ext.get("storageType"), 1);
            FieldMeta fm = new FieldMeta();
            fm.setName(fieldName);
            fm.setStorageType(StorageType.fromCode(storageType));
            if (storageType == 2) {
                // EXPAND：子字段名列表 → 列名映射。
                // 表单对象子字段 key 为驼峰（contactName），列名=子字段名转下划线（contact_name），
                // 与 tableInsert 的 StrUtil.toCamelCase(subField) 查询语义一致
                Map<String, String> expandFields = new LinkedHashMap<>();
                List<String> expandList = ext.get("expandFields") instanceof List
                        ? (List<String>) ext.get("expandFields") : new ArrayList<>();
                for (String subField : expandList) {
                    if (StrUtil.isNotEmpty(subField)) {
                        expandFields.put(StrUtil.toCamelCase(subField), StrUtil.toUnderlineCase(subField));
                    }
                }
                fm.setExpandFields(expandFields);
            } else if (storageType == 4 || storageType == 5) {
                // ONE2ONE/ONE2MANY：schemaId → 真实表名；字段 id → 列名
                String targetSchemaId = ext.getStr("targetTable");
                if (StrUtil.isNotEmpty(targetSchemaId)) {
                    Dict refSchema = schemaApi.getSchema(Convert.toLong(targetSchemaId, -1L));
                    String targetTable = refSchema == null ? null : refSchema.getStr("tableName");
                    if (StrUtil.isNotEmpty(targetTable)) {
                        fm.setTargetTable(targetTable);
                    }
                }
                String fkId = ext.getStr("foreignKey");
                if (StrUtil.isNotEmpty(fkId) && fm.getTargetTable() != null) {
                    Dict refSchema = schemaApi.getSchema(fm.getTargetTable(), false);
                    List<Dict> refColumns = refSchema == null ? null : (List<Dict>) refSchema.get("columns");
                    if (refColumns != null) {
                        for (Dict refColumn : refColumns) {
                            if (StrUtil.equals(fkId, refColumn.getStr("id"))) {
                                fm.setForeignKey(StrUtil.toUnderlineCase(refColumn.getStr("fieldCamelName")));
                                break;
                            }
                        }
                    }
                }
            }
            fields.add(fm);
        }
        meta.setFields(fields);
        return meta;
    }
}
