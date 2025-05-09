package com.mldong.modules.dev.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.dev.entity.SchemaField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "模型字段分页查询参数")
@Data
// ==
public class SchemaFieldPageParam extends PageParam<SchemaField> {
}