package com.mldong.modules.dev.provider;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.lang.Dict;
import com.mldong.modules.dev.api.SchemaApi;
import com.mldong.modules.dev.entity.Schema;
import com.mldong.modules.dev.entity.SchemaField;
import com.mldong.modules.dev.service.SchemaService;
import com.mldong.modules.dev.vo.SchemaVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * @author mldong
 * @date 2024/3/25
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SchemaApiProvider implements SchemaApi {
    private final SchemaService schemaService;
    @Override
    public Dict getSchema(Long id) {
        Schema schema = schemaService.getById(id);
        if(schema!=null) {
            return BeanUtil.toBean(schemaService.getByTableName(schema.getTableName()),Dict.class);
        }
        return Dict.create();
    }

    @Override
    public Dict getSchema(String tableName) {
            return getSchema(tableName,true);
    }
    @Override
    public Dict getSchema(String tableName, boolean hasGroup) {
        Dict res = Dict.create();
        try{
            SchemaVO vo = schemaService.getByTableName(tableName,hasGroup);
            if(vo!=null) {
                res.putAll(BeanUtil.toBean(vo,Dict.class));
                res.set("ext",BeanUtil.toBean(vo.getExt(),Dict.class));
                // 确保类型都是Dict
                List<Dict> columns = vo.getColumns().stream().map(item->{
                    Dict dict = Dict.create();
                    dict.putAll(BeanUtil.toBean(item,Dict.class));
                    dict.set("ext",BeanUtil.toBean(item.getExt(),Dict.class));
                    return dict;
                }).collect(Collectors.toList());
                res.put("columns",columns);
            }
        } catch (Exception ignore){
            log.error("获取元数据异常",ignore);
        }
        return res;
    }

    @Override
    public String getSchemaFieldComponent(String tableName, String fieldName) {
        SchemaVO vo = schemaService.getByTableName(tableName);
        if(vo!=null) {
            SchemaField schemaField = vo.getColumns().stream().filter(item->item.getFieldName().equals(fieldName)).findAny().orElse(null);
            if(schemaField!=null) {
                return schemaField.getComponent();
            }
        }
        return null;
    }

    @Override
    public boolean validateTableName(String tableName) {
        return schemaService.validateTableName(tableName);
    }

    @Override
    public boolean validateTableField(String tableName, String... fieldName) {
        return schemaService.validateTableField(tableName,fieldName);
    }

    @Override
    public Dict filterTableFields(String tableName, Dict formData) {
        return schemaService.filterTableFields(tableName,formData);
    }
}
