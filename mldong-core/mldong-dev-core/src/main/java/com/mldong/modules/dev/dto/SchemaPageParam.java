package com.mldong.modules.dev.dto;

import com.mldong.base.PageParam;
import com.mldong.modules.dev.entity.Schema;
import lombok.Data;

@io.swagger.v3.oas.annotations.media.Schema(description = "模型分页参数")
@Data
// ==
public class SchemaPageParam extends PageParam<Schema> {

}