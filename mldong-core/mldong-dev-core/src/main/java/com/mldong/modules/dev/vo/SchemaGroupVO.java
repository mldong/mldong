package com.mldong.modules.dev.vo;

import com.mldong.modules.dev.entity.SchemaGroup;
import lombok.Data;

import java.util.List;

/**
 * <p>
 * 模型分组
 * </p>
 *
 * @author mldong
 * @since 2024-01-17
 */
@Data
@io.swagger.v3.oas.annotations.media.Schema(name = "SchemaGroupVO对象", description = "模型分组VO")
public class SchemaGroupVO extends SchemaGroup {
    @io.swagger.v3.oas.annotations.media.Schema(description = "模型列表")
    private List<SchemaVO> schemaList;
}
